package cn.astriafr.acobattery.daemon;

import org.json.JSONObject;

public final class K80BatteryTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args)throws Exception {
        check(DeviceBatteryProfile.isK80Pro("Xiaomi","miro","24122RKC7C"));
        check(!DeviceBatteryProfile.isK80Pro("Xiaomi","other","other"));
        check(!DeviceBatteryProfile.isK80Pro("other","miro","24122RKC7C"));
        for(double raw:new double[]{-431000,0,431000}){
            Core.Reading r=new Core.Reading();r.cellCount=1;
            Core.applySystem(r,4150,DeviceBatteryProfile.androidCurrent(raw,true),35);
            check(r.chargingCurrent()==-raw/1000);
            check(DeviceBatteryProfile.androidCurrent(raw,false)==raw);
        }
        check(Double.isNaN(DeviceBatteryProfile.androidCurrent(Double.NaN,true)));
        check(DeviceBatteryProfile.capacityMah("4889000")==4889);
        for(String bad:new String[]{"","-1","NaN","4889","9223372036854775807"})
            check(DeviceBatteryProfile.capacityMah(bad)==null);
        if(args.length>0&&args[0].equals("--device")){
            check(BatteryService.k80Pro());
            check(BatteryService.detectCellCount()==1);
            android.content.Context ctx=Admin.context();
            Core.Reading reading=BatteryService.readHardware(ctx,null,1);
            check(reading.valid()&&reading.error.isEmpty());
            Core.Reading counter=new Core.Reading();
            BatteryService.readRemainingCapacity(null,counter);
            check(Core.finite(counter.rm)&&counter.rmSource.equals("charge_counter"));
            JSONObject info=new BatteryService(ctx).batteryInfoSnapshot(false);
            check(info.getInt("fcc")>0&&info.getInt("soh")>0&&info.getInt("cycles")>=0);
            check(!info.getString("batteryType").isEmpty());
            JSONObject live=BatteryService.readingJson(reading,false);
            BatteryService.addChargingInfo(live,BatteryService.readBatteryLog());
            System.out.println(new JSONObject().put("reading",live).put("batteryInfo",info).put("counterMah",counter.rm));
        }
        System.out.println("K80 battery profile passed");
    }
}
