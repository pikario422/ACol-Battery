package cn.astriafr.acobattery.daemon;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** A shared scalar must restore its original value, never assume zero is the user's default. */
final class McaRatio {
    interface Io {String read()throws IOException;void write(int value)throws IOException;}
    private final Io io;
    private final File journal;
    private final String boot;
    McaRatio(Io io,File journal,String boot){this.io=io;this.journal=journal;this.boot=boot;}
    private int[] state()throws IOException {
        if(!journal.exists())return null;
        String[] parts=new String(Files.readAllBytes(journal.toPath()),StandardCharsets.UTF_8).trim().split(" ");
        if(parts.length!=3)throw new IOException("快充比例恢复记录损坏，拒绝覆盖。");
        if(!parts[0].equals(boot)){Files.delete(journal.toPath());return null;}
        return new int[]{parse(parts[1]),parse(parts[2])};
    }
    static int parse(String value)throws IOException {
        if(!value.matches("[0-9]{1,2}"))throw new IOException("快充比例读数无效。");
        return Integer.parseInt(value);
    }
    synchronized int current()throws IOException {return parse(io.read());}
    synchronized boolean configured()throws IOException{return state()!=null;}
    private void save(int original,int requested)throws IOException {
        if(boot.isEmpty())throw new IOException("无法识别本次开机，不能安全保存恢复状态。");
        Path next=Paths.get(journal.getPath()+".next");
        Files.write(next,(boot+" "+original+" "+requested).getBytes(StandardCharsets.UTF_8));
        Files.move(next,journal.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    }
    synchronized void apply(int percent)throws IOException {
        if(percent<10||percent>99)throw new IOException("快充比例范围为 10–99%。");
        int before=current();int[] saved=state();
        if(saved!=null&&before!=saved[1])throw new IOException("快充比例已由系统或其他工具修改，请先撤销本应用设置。");
        int original=saved==null?before:saved[0];
        int target=original==0?percent:Math.min(original,percent);
        save(original,target);
        try{io.write(target);if(current()!=target)throw new IOException("快充比例写入未生效。");}
        catch(IOException error){
            try{if(current()==target){io.write(before);if(current()!=before)throw new IOException("快充比例回退失败。");}
                if(saved==null)Files.deleteIfExists(journal.toPath());else save(saved[0],saved[1]);
            }catch(IOException restore){error.addSuppressed(restore);}
            throw error;
        }
    }
    synchronized void restore()throws IOException {
        int[] saved=state();if(saved==null)return;
        int value=current();
        if(value==saved[1]){io.write(saved[0]);if(current()!=saved[0])throw new IOException("快充比例恢复失败。");}
        // If another owner changed the scalar, preserve that value and relinquish our claim.
        Files.deleteIfExists(journal.toPath());
    }
}
