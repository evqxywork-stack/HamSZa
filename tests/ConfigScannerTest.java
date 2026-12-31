package dev.modguard;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class ConfigScannerTest {
    private static File cache;
    private static final String LABEL="Possible cheat-related config setting";
    private static int checked;
    private static void check(boolean yes,String label){if(!yes)throw new AssertionError(label);checked++;}
    private static Scanner.Result scan(String name,String text)throws IOException{
        return new Scanner().scan(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)),name,cache);
    }
    private static int count(Scanner.Result r){return r.findings.containsKey(LABEL)?r.findings.get(LABEL).count:0;}
    private static void correct(String name,String text,int expected)throws IOException {
        Scanner.Result r=scan(name,text);
        check(!r.incomplete&&r.format.equals("TEXT CONFIG")&&count(r)==expected&&!r.strong(),name+" count="+count(r)+" "+r.report());
    }
    private static void rejected(String name,String text)throws IOException{
        Scanner.Result r=scan(name,text);
        check(r.incomplete&&count(r)==0,name+" is incomplete and does not infer evidence");
    }
    public static void main(String[] args)throws Exception{
        cache=Files.createTempDirectory("mg-config-test").toFile();
        try {
            correct("client.json","{\"aimAssist\":true,\"triggerbot\":false,\"autoclicker\":\"true\",\"xray\":1}",1);
            correct("client.json","{\"mods\":{\"KillAura\":{\"enabled\":true},\"TriggerBot\":{\"enabled\":false},\"FreeCam\":{\"active\":true}}}",2);
            correct("client.json","{\"modules\":[{\"name\":\"Silent Aim\",\"enabled\":true},{\"id\":\"AutoTotem\",\"enabled\":true},{\"name\":\"AimAssist\",\"enabled\":false}]}",2);
            correct("client.json","{\"text\":\"killAura: true\",\"name\":\"KillAura\",\"enabled\":\"true\"}",0);
            correct("client.json","{\"killAura\":{\"active\":true,\"enabled\":false}}",0);
            correct("client.json","{\"kill\\u0041ura\":true}",1);
            correct("client.json","{\"ordinary\":[[],null,-12.5e+4,0,{\"x\":false}]}",0);
            rejected("client.json","{\"aimAssist\":true,\"aimAssist\":false}");
            rejected("client.json","{\"aimAssist\":true} appended");
            rejected("client.json","{\"aimAssist\":true,}");
            rejected("client.json","{\"aimAssist\":true,\"invalid\":01}");
            rejected("client.json","{\"aimAssist\":true,\"invalid\":\"\\x\"}");
            correct("client.json5","{aimAssist:true, /* comment */ triggerbot:false,}",1);
            correct("client.json5","{modules:[{name:'KillAura',enabled:true,},], // comment\n ordinary:true}",1);
            rejected("client.json5","{aimAssist:true, aimAssist:false}");
            rejected("client.json5","{aimAssist:true /* bad comment}");
            StringBuilder deep=new StringBuilder();for(int i=0;i<45;i++)deep.append("[");deep.append("true");for(int i=0;i<45;i++)deep.append("]");
            rejected("client.json",deep.toString());

            correct("client.toml","aim_assist = true\ntriggerbot = false\n[modules.KillAura]\nenabled = true\n[modules.freecam]\nenabled = \"true\"\n",2);
            correct("client.toml","modules.triggerbot.enabled = true\n",1);
            rejected("client.toml","name = KillAura\nenabled = true\n");
            correct("client.ini","[killaura]\nenabled=true\n[modules.triggerbot]\nenabled=false\n",1);
            correct("client.properties","modules.aimAssist.enabled=true\nxray=false\n#triggerbot=true\n",1);
            correct("client.properties","triggerbot true\nKill Aura=true\n",1);
            correct("client.cfg","triggerbot: true # checked setting\nkillAura=false\n;freecam=true\n",1);
            rejected("client.toml","[aimassist]\nenabled = true\n[[array]]\n");
            rejected("client.ini","[aimassist]\nenabled = true\nenabled = false\n");
            rejected("client.properties","aimAssist=true\\\ntriggerbot=false\n");
            rejected("client.cfg","aimAssist=true\nthis is not an assignment\n");
            correct("options.txt","fov:90\nvsync:true\n",0);

            correct("client.yaml","# triggerbot: true\nkill_aura: true\nautoClicker: false\n",1);
            correct("client.yaml","modules:\n  KillAura:\n    enabled: true\n  SilentAim:\n    enabled: false\n",1);
            correct("client.yml","modules:\n  - name: AimAssist\n    enabled: true\n  - id: TriggerBot\n    enabled: false\n  - module: KillAura\n    active: true\n",2);
            correct("client.yml","name: \"FreeCam\"\nenabled: \"true\"\n",0);
            rejected("client.yaml","killAura: true\nalias: &a\n");
            rejected("client.yaml","killAura: true\ntext: |\n  enabled: true\n");
            rejected("client.yaml","killAura: true\n  triggerbot: false\n");
            rejected("client.yaml","killAura: true\nkillAura: false\n");
            rejected("client.yaml","killAura: true\n\ttriggerbot: false\n");
            Scanner.Result r=scan("client.json","{\n\"name\":\"KillAura\",\n\"enabled\":true,\n\"password\":\"PRIVATE_VALUE\",\"PRIVATE_KEY\":\"secret\"\n}");
            check(count(r)==1&&r.report().contains("Line 3")&&!r.report().contains("PRIVATE_VALUE")&&!r.report().contains("PRIVATE_KEY"),"redacted evidence");
            Scanner.Result p=scan("access_token.json","{\"KillAura\":true}");
            check(p.incomplete&&p.bytes==0&&!p.review(),"private file skipped");
            byte[] binary={0,(byte)0xFF};
            Scanner.Result b=new Scanner().scan(new ByteArrayInputStream(binary),"client.cfg",cache);
            check(b.incomplete&&!b.review(),"binary incomplete");
            Scanner.Result big=new Scanner().scan(new ByteArrayInputStream(new byte[ConfigScanner.MAX_BYTES+1]),"client.json",cache);
            check(big.incomplete&&!big.review(),"over-limit incomplete");
            check(cache.list().length==0,"cache cleanup");
            System.out.println("ConfigScannerTest: "+checked+" checks passed");
        } finally {cache.delete();}
    }
}
