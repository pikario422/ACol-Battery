package cn.astriafr.acobattery.daemon;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import org.json.JSONObject;

/** Xiaomi MCA ordinary buck votes. Never override another voter or use debug clients. */
final class McaCharging {
    static final String ACTION="set_xiaomi_charge";
    static final String ROOT="/sys/class/xm_power/charger/charge_interface/";
    static final String CLIENT="acol_k80";
    static final String QUICK="/sys/class/xm_power/charger/quick_charge/";
    private static final McaRatio RATIO=new McaRatio(new McaRatio.Io(){
        public String read(){return McaCharging.read(QUICK+"current_ration");}
        public void write(int value)throws IOException{writeScalar(QUICK+"current_ration",value);}
    },new File(Owner.BASE,"mca-ratio.state"),read("/proc/sys/kernel/random/boot_id"));
    static void writeScalar(String path,int value)throws IOException{
        try(FileOutputStream out=new FileOutputStream(path)){out.write((value+"\n").getBytes(StandardCharsets.UTF_8));}
    }
    static boolean available(){return BatteryService.k80Pro()&&Files.exists(Paths.get(ROOT,"charge_enable"));}
    static String read(String path){try{return new String(Files.readAllBytes(Paths.get(path)),StandardCharsets.UTF_8).trim();}catch(IOException e){return "";}}
    static JSONObject effective(String text)throws Exception {return effective(text,"buck");}
    static JSONObject effective(String text,String channel)throws Exception {
        for(String line:text.split("\\r?\\n")){
            java.util.regex.Matcher m=java.util.regex.Pattern.compile("^"+java.util.regex.Pattern.quote(channel)+" eff_client:([^\\s]+) (-?[0-9]+)$").matcher(line.trim());
            if(m.matches())return new JSONObject().put("client",m.group(1)).put("value",Integer.parseInt(m.group(2)));
        }
        return new JSONObject().put("value",JSONObject.NULL).put("client","");
    }
    static synchronized JSONObject snapshot()throws Exception {
        String protocol=read("/sys/class/qcom-battery/usb_real_type");
        return new JSONObject().put("protocol",protocol).put("canControl",available()&&protocol.equals("SDP"))
            .put("canPause",available()&&(protocol.equals("SDP")||protocol.equals("PD_PPS")))
            .put("canSuspend",available()&&(protocol.equals("SDP")||protocol.equals("PD_PPS")))
            .put("canFastDisable",available()&&protocol.equals("PD_PPS"))
            .put("canRatio",available()&&protocol.equals("PD_PPS")&&read(QUICK+"current_ration").matches("[0-9]{1,2}"))
            .put("ratio",read(QUICK+"current_ration")).put("ratioConfigured",RATIO.configured())
            .put("suspend",effective(read(ROOT+"input_suspend")))
            .put("quickSuspend",effective(read(ROOT+"input_suspend"),"quick"))
            .put("pdVerified",read("/sys/class/qcom-battery/pd_verifed"))
            .put("quickEnabled",effective(read(ROOT+"charge_enable"),"quick"))
            .put("battery",effective(read(ROOT+"ichg_limit"))).put("input",effective(read(ROOT+"iin_limit")))
            .put("enabled",effective(read(ROOT+"charge_enable")))
            .put("qmax",read("/sys/class/xm_power/fg_master/qmax"))
            .put("cutoff",read("/sys/class/xm_power/fg_master/cutoff_vol"))
            .put("manufactureDate",read("/sys/class/xm_power/fg_master/manufacturing_date"));
    }
    static void validate(String key,String value)throws IOException {
        if(!value.matches("[0-9]{1,4}"))throw new IOException("参数无效。");
        int v=Integer.parseInt(value);
        if(key.equals("reset")&&v==0||(key.equals("pause")||key.equals("suspend")||key.equals("fast_disable"))&&v<=1)return;
        if(key.equals("ratio")&&(v==0||v>=10&&v<=99))return;
        if((key.equals("battery")||key.equals("input"))&&(v==0||v>=300&&v<=(key.equals("battery")?5000:3000)))return;
        throw new IOException("限流值无效：电池 300–5000 mA，输入 300–3000 mA；0 为撤销限制。");
    }
    private static void write(String node,int value)throws IOException {write(node,"buck",value);}
    private static void write(String node,String channel,int value)throws IOException {
        // Sysfs requires one complete write; do not use atomic file replacement here.
        writeVote(node,channel,CLIENT,value);
    }
    private static void writeVote(String node,String channel,String client,int value)throws IOException {
        try(FileOutputStream out=new FileOutputStream(ROOT+node)){
            out.write((client+" "+channel+" "+value+"\n").getBytes(StandardCharsets.UTF_8));
        }
    }
    static synchronized void reset()throws IOException {
        if(!available())return;
        IOException failure=null;
        try{RATIO.restore();}catch(IOException e){failure=e;}
        for(String channel:new String[]{"quick","buck"})try{writeVote("input_suspend",channel,"acol_k80_input",0);}catch(IOException e){failure=e;}
        try{writeVote("charge_enable","quick","acol_k80_fast",1);}catch(IOException e){failure=e;}
        try{write("charge_enable","quick",1);}catch(IOException e){failure=e;}
        for(String node:new String[]{"charge_enable","ichg_limit","iin_limit"})try{write(node,node.equals("charge_enable")?1:0);}catch(IOException e){failure=e;}
        if(failure!=null)throw failure;
    }
    static synchronized JSONObject apply(String key,String value)throws Exception {
        validate(key,value);
        if(!available())throw new IOException("当前设备未发现已适配的小米 MCA 接口。");
        int v=Integer.parseInt(value);
        if(key.equals("reset")){reset();return snapshot();}
        if(key.equals("ratio")){
            if(v==0)RATIO.restore();
            else{
                if(!read("/sys/class/qcom-battery/usb_real_type").equals("PD_PPS"))throw new IOException("快充比例仅适用于 PD_PPS。");
                RATIO.apply(v);
            }
            return snapshot();
        }
        if(key.equals("fast_disable")||key.equals("suspend")){
            String protocol=read("/sys/class/qcom-battery/usb_real_type");
            if(v!=0&&!protocol.equals("PD_PPS")&&!(key.equals("suspend")&&protocol.equals("SDP")))throw new IOException("当前协议未验证此功能。");
            boolean suspend=key.equals("suspend");
            String node=suspend?"input_suspend":"charge_enable",client=suspend?"acol_k80_input":"acol_k80_fast";
            String[] channels=suspend?new String[]{"quick","buck"}:new String[]{"quick"};
            int target=suspend?v:1-v;
            try{
                for(String channel:channels)writeVote(node,channel,client,target);
                for(String channel:channels){
                    JSONObject result=effective(read(ROOT+node),channel);
                    if(result.isNull("value")||v==1&&result.getInt("value")!=target)throw new IOException("通道状态未确认："+channel);
                }
            }catch(Exception error){
                for(String channel:channels)try{writeVote(node,channel,client,suspend?0:1);}catch(Exception rollback){error.addSuppressed(rollback);}
                throw error;
            }
            return snapshot();
        }
        if(key.equals("pause")){
            String protocol=read("/sys/class/qcom-battery/usb_real_type");
            if(v!=0&&!protocol.equals("SDP")&&!protocol.equals("PD_PPS"))throw new IOException("当前协议尚未验证暂停功能。");
            try{
                write("charge_enable","quick",1-v);
                write("charge_enable","buck",1-v);
                String feedback=read(ROOT+"charge_enable");
                for(String channel:new String[]{"buck","quick"}){
                    JSONObject result=effective(feedback,channel);
                    if(result.isNull("value")||v==1&&result.getInt("value")!=0)throw new IOException("无法确认充电通道状态："+channel);
                }
            }catch(Exception error){
                for(String channel:new String[]{"quick","buck"})try{write("charge_enable",channel,1);}catch(Exception rollback){error.addSuppressed(rollback);}
                throw error;
            }
            return snapshot();
        }
        if(v!=0&&!read("/sys/class/qcom-battery/usb_real_type").equals("SDP"))throw new IOException("目前仅验证了普通 USB（SDP）充电；仍可撤销限制。");
        String node=key.equals("battery")?"ichg_limit":key.equals("input")?"iin_limit":"charge_enable";
        int target=key.equals("pause")?1-v:v;
        try{
            write(node,target);
            JSONObject result=effective(read(ROOT+node));
            if(result.isNull("value"))throw new IOException("无法读回充电设置。");
            int actual=result.getInt("value");
            if(v!=0&&(key.equals("pause")?actual!=0:actual>v))throw new IOException("驱动未接受限流设置。");
        }catch(Exception error){
            try{write(node,key.equals("pause")?1:0);}catch(Exception rollback){error.addSuppressed(rollback);}
            throw error;
        }
        return snapshot();
    }
}
