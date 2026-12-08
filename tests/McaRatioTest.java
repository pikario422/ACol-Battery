package cn.astriafr.acobattery.daemon;
import java.io.*;
import java.nio.file.*;

public final class McaRatioTest {
    static final class Fake implements McaRatio.Io {
        int value;boolean failOnce;
        Fake(int value){this.value=value;}
        public String read(){return String.valueOf(value);}
        public void write(int v)throws IOException{value=v;if(failOnce){failOnce=false;throw new IOException("injected write failure");}}
    }
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception {
        File dir=Files.createTempDirectory("mca-ratio-test").toFile(),state=new File(dir,"state");
        Fake io=new Fake(0);McaRatio control=new McaRatio(io,state,"boot1");
        control.apply(50);check(io.value==50&&control.configured());
        control=new McaRatio(io,state,"boot1");control.apply(75);check(io.value==75);control.restore();check(io.value==0&&!state.exists());
        io.value=40;control.apply(90);check(io.value==40);control.apply(20);check(io.value==20);control.restore();check(io.value==40);
        io.value=0;control.apply(50);io.value=60;try{control.apply(75);throw new AssertionError();}catch(IOException expected){}control.restore();check(io.value==60&&!state.exists());
        io.value=0;io.failOnce=true;try{control.apply(50);throw new AssertionError();}catch(IOException expected){}check(io.value==0&&!state.exists());
        control.apply(50);io.value=0;control=new McaRatio(io,state,"boot2");control.restore();check(io.value==0&&!state.exists());
        for(int invalid:new int[]{-1,0,9,100})try{control.apply(invalid);throw new AssertionError();}catch(IOException expected){}
        check(!state.exists());Files.delete(dir.toPath());
        System.out.println("MCA ratio: original restore, process restart, boot change, concurrent owner, bounds and rollback passed");
    }
}
