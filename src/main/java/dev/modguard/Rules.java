package dev.modguard;

import java.util.*;
import java.util.regex.Pattern;

/** Indicators, not executable mod logic. Reference combinations remain review-only. */
final class Rules {
    static final String[] CLIENTS={"Meteor Client","Wurst Client","LiquidBounce","ThunderHack Recode","NovaClient","Donut Client"};
    static final String[] PREFIX={"meteordevelopment/meteorclient/","net/wurstclient/","net/ccbluex/liquidbounce/","thunder/hack/","com/profps/client/","dev/donut/client/"};
    static final String[] ANCHOR={"MeteorClient","WurstClient","LiquidBounce","ThunderHack","ProFPSClient","DonutClient"};
    static final String[] CATEGORIES={"Auto attack / KillAura","Aim assistance / AimAssist","AutoClicker / attack automation","Reach / attack range","Velocity / AntiKnockback","Fly / Speed / movement","X-Ray / ore detection","ESP / Tracers","Freecam / camera","AutoTotem / AutoCrystal / automation","Network packet manipulation"};
    static final String[][] TOKENS={
        {"killaura","triggerbot","anchoraura","crystalaura","clickaura","multiaura","aura hack"},
        {"aimassist","aimbot","silentaim","aim assist"},
        {"autoclicker","auto clicker","autoattack","auto attack","clickerhack"},
        {"reachhack","reach hack","extendedreach","hitboxhack","hitboxexpand","reachmodifier","reachcontroller"},
        {"antiknockback","anti knockback","velocityhack","no knockback","antikb"},
        {"flyhack","flight hack","speedhack","speed hack","jesus hack","noslowdown","noslow","nofall","noclip","elytrafly"},
        {"xray","x ray","oreesp","ore esp"},
        {"wallhack","wall hack","entityesp","playeresp","tracers","esp hack","storageesp","chams"},
        {"freecam","free cam","freecamera"},
        {"autototem","auto totem","autocrystal","auto crystal","autoarmor","auto armor","autoshield"},
        {"blinkhack","blink hack","packetfly","packet fly","criticals hack","fake lag","fakelag"}
    };
    static final class Signal {
        final String category, reason; final int strength;
        Signal(String c,String r,int s){category=c;reason=r;strength=s;}
    }
    static String normalized(String s){
        return s.replaceAll("([a-z0-9])([A-Z])","$1 $2").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+"," ");
    }
    private static boolean named(String text,String t) {
        String compact=normalized(text).replace(" ","");
        String shortName=t.replace(" ","");
        if(shortName.length()>5)return compact.contains(shortName);
        return (" "+normalized(text)+" ").contains(" "+t+" ");
    }
    static List<Signal> inspect(ClassFile c){
        List<Signal> signals=new ArrayList<>();
        String name=c.name.substring(c.name.lastIndexOf('/')+1);
        String norm=normalized(name);
        boolean defensive=norm.contains("detector")||norm.contains("anticheat")||norm.contains("anti cheat")||norm.contains(" test")||norm.contains(" check")||norm.contains("config");
        Set<Integer> names=new LinkedHashSet<>(); Set<Integer> fromStrings=new HashSet<>();
        if(!defensive)for(int i=0;i<TOKENS.length;i++)for(String t:TOKENS[i])if(named(name,t)){names.add(i);break;}
        StringBuilder refText=new StringBuilder();for(ClassFile.Ref r:c.references)refText.append(r.text()).append('\n');
        String r=refText.toString();
        boolean attack=has(r,"attackentity","multiplayergamemode.attack","clientplayerinteractionmanager.attack","method_2918");
        boolean aim=has(r,"setyaw","setpitch","setyrot","setxrot","method_36456","method_36457");
        boolean target=has(r,"getentities","getplayers","getotherentities","getnearest","crosshairtarget","hitresult","pickentity");
        boolean press=has(r,"keybinding.setpressed","keymapping.setdown","keymapping.click","mousehandler","method_23481");
        boolean move=has(r,"setvelocity","setdeltamovement","movementinput","setonGround".toLowerCase(Locale.ROOT),"method_18799");
        boolean send=has(r,"sendpacket","clientconnection.send","connection.send","clientpacketlistener.send","method_2883");
        boolean motionPacket=has(r,"playermovec2spacket","serverboundmoveplayerpacket","serverboundplayercommandpacket","clientboundsetentitymotionpacket");
        boolean overlay=has(r,"drawbox","renderbox","renderoutline","vertexconsumer","renderlayer","rendertype");
        boolean depth=has(r,"disabledepthtest","depthmask","depthfunc","gl_depth_test");
        boolean inventory=has(r,"clickslot","handleinventorymouseclick","interactblock","useitemon","useitem");
        boolean block=has(r,"blockstate","blockrender","blockmodel","bakedmodel","renderblock","blockpos");
        boolean camera=has(r,"setcameraentity","getcameraentity","gamecamera","camera.setposition","camera.setrotation","cameraupdate");
        boolean velocity=has(r,"entityvelocityupdate","setvelocity","setdeltamovement","clientboundsetentitymotionpacket");
        boolean reach=has(r,"getentityinteractionrange","getblockinteractionrange","interactionrange","entity_interaction_range","block_interaction_range");
        boolean[] contextual={attack,aim,press||attack,reach,velocity,move||motionPacket,block,overlay||target,camera,inventory,send||motionPacket};
        for(String str:c.strings){
            if(str.length()>80||str.length()<4)continue;
            String candidate=normalized(str).trim().replace(" ","");
            for(int i=0;i<TOKENS.length;i++)for(String t:TOKENS[i])
                if(candidate.equals(t.replace(" ",""))&&!names.contains(i)&&!defensive){
                    signals.add(new Signal(CATEGORIES[i],contextual[i]?"String constant and related game API references":"Matching string constant; functionality not confirmed",contextual[i]?2:1));
                    names.add(i);fromStrings.add(i);break;
                }
        }
        for(int i:names)if(!fromStrings.contains(i))signals.add(new Signal(CATEGORIES[i],contextual[i]?"Class name and related game API references":"Class name resembles a feature; review required",contextual[i]?2:1));
        // Structural combinations continue to work if the mod's own names are shortened.
        // They are not proof: legitimate mods can use the same APIs.
        if(attack&&target&&aim&&!names.contains(0))signals.add(new Signal(CATEGORIES[0],"One class references attacks, target selection and player rotation",2));
        if(attack&&press&&!names.contains(2))signals.add(new Signal(CATEGORIES[2],"Attack and input-control references in one class",2));
        if(move&&send&&motionPacket&&!names.contains(5))signals.add(new Signal(CATEGORIES[5],"Movement changes alongside movement packet transmission",2));
        if(overlay&&depth&&target&&!names.contains(7))signals.add(new Signal(CATEGORIES[7],"Rendering, depth control and entity selection",2));
        if(camera&&move&&!names.contains(8))signals.add(new Signal(CATEGORIES[8],"Camera and movement control in one class",2));
        boolean runtimeLoad=(has(r,"java/lang/classloader.defineclass","java/lang/invoke/methodhandles$lookup.defineclass","java/net/urlclassloader","java/lang/system.loadlibrary","java/lang/runtime.load",".defineclass ","java/lang/classloader.loadclass"));
        boolean reflective=has(r,"java/lang/reflect/method.invoke","java/lang/reflect/field.setaccessible","java/lang/reflect/proxy.newproxyinstance");
        if(reflective&&has(r,"java/lang/class.getclassloader","java/lang/class.forname","java/lang/classloader.getresource","fabriclauncher.gettargetclassloader"))signals.add(new Signal("Reflection and class-loader access","Reflection and class-loader references; may be ordinary compatibility code",0));
        boolean cipher=has(r,"javax/crypto/cipher","java/util/base64$decoder.decode");
        if(runtimeLoad)signals.add(new Signal("Dynamic code loading",cipher?"Class or library loading alongside decoding/encryption":"Dynamic class or native library loading references",0));
        return signals;
    }
    private static boolean has(String text,String... options){for(String s:options)if(text.contains(s))return true;return false;}
}
