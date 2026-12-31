package dev.modguard;

import java.util.*;

/** Reference-based capability inventory, not runtime behavior or a taint/data-flow proof. */
final class Capabilities {
    static List<Rules.Signal> inspect(ClassFile clazz) {
        boolean network=false,networkClient=false,files=false,process=false,nativeCode=false,reflection=false,
                define=false,systemValues=false,session=false,credentialString=false,input=false,clipboard=false,crypto=false;
        for(ClassFile.Ref ref:clazz.references) {
            String owner=ref.owner,method=ref.name;
            if(owner.startsWith("java/net/")||owner.startsWith("java/net/http/")||owner.startsWith("okhttp3/")||
                    owner.startsWith("org/apache/http/")||owner.startsWith("io/netty/"))network=true;
            if((owner.equals("java/net/URL")&&(method.equals("openConnection")||method.equals("openStream")))||
                    owner.startsWith("java/net/http/")||owner.startsWith("okhttp3/")||owner.startsWith("org/apache/http/")||
                    owner.equals("java/net/HttpURLConnection")||owner.equals("javax/net/ssl/HttpsURLConnection"))networkClient=true;
            if(owner.startsWith("java/nio/file/")||owner.equals("java/io/FileInputStream")||owner.equals("java/io/FileOutputStream")||owner.equals("java/io/RandomAccessFile"))files=true;
            if((owner.equals("java/lang/ProcessBuilder")&&method.equals("start"))||(owner.equals("java/lang/Runtime")&&method.equals("exec")))process=true;
            if((owner.equals("java/lang/System")||owner.equals("java/lang/Runtime"))&&(method.equals("load")||method.equals("loadLibrary")))nativeCode=true;
            if(owner.startsWith("java/lang/reflect/")||owner.equals("java/lang/Class")&&method.equals("forName"))reflection=true;
            if((owner.equals("java/lang/ClassLoader")||owner.equals("java/lang/invoke/MethodHandles$Lookup")||owner.equals("java/security/SecureClassLoader"))&&method.startsWith("defineClass"))define=true;
            if(owner.equals("java/lang/System")&&(method.equals("getenv")||method.equals("getProperty")))systemValues=true;
            String lo=owner.toLowerCase(Locale.ROOT);
            if(lo.startsWith("net/minecraft/")&&(lo.contains("session")||lo.endsWith("/user")||lo.contains("authservice")))session=true;
            if(owner.equals("java/awt/Robot")||owner.equals("org/lwjgl/glfw/GLFW")&&(method.equals("glfwSetCursorPos")))input=true;
            if(owner.startsWith("java/awt/datatransfer/"))clipboard=true;
            if(owner.startsWith("javax/crypto/")||owner.equals("java/util/Base64$Decoder"))crypto=true;
        }
        for(String str:clazz.strings)if(str.length()<=80){
            String key=str.toLowerCase(Locale.ROOT).replaceAll("[^a-z]","");
            if(key.equals("accesstoken")||key.equals("refreshtoken")||key.equals("sessiontoken")||key.equals("authorization")||key.equals("clientsecret"))credentialString=true;
        }
        List<Rules.Signal> r=new ArrayList<>();
        if(network)r.add(info("Network API","References to networking APIs; common in legitimate mods."));
        if(files)r.add(info("File API","References to filesystem APIs; actual file access was not observed."));
        if(reflection||define)r.add(info("Reflection / class definition","References to reflection or class definition APIs."));
        if(nativeCode)r.add(info("Native library loading","References to native library loading APIs; contents may be uninspectable."));
        if(crypto)r.add(info("Crypto / encoding","References to decoding or cryptographic APIs; not proof of hidden code."));
        if(input)r.add(info("Input / cursor control","References to input or cursor control APIs; may be legitimate."));
        if(clipboard)r.add(info("Clipboard access","References to clipboard APIs; actual content was not collected."));
        if(process)r.add(new Rules.Signal("Capability: external process launch","Process launch API references. May be a legitimate launcher or helper; inspect provenance.",0));
        if(networkClient&&define)r.add(new Rules.Signal("Capability combination: network + class definition","HTTP-client and class-definition references coexist in one class. Potential runtime retrieval/loading; no actual transfer or execution observed.",2));
        if(networkClient&&session&&credentialString)r.add(new Rules.Signal("Capability combination: network + session identifiers","HTTP, game-session and credential-related string references coexist in one class. This does not establish a data flow or credential theft.",2));
        if(process&&files&&networkClient)r.add(new Rules.Signal("Capability combination: network + files + processes","HTTP, file and process launch references coexist in one class. Review the origin; this is not proof of malware or cheating.",2));
        return r;
    }
    private static Rules.Signal info(String name,String evidence){return new Rules.Signal("Capability: "+name,evidence,0);}
}
