package dev.modguard;
import java.util.Locale;
final class FolderPolicy {
    static final int MAX_FOLDERS=8, MAX_FILES=500, MAX_VISITED=12000, MAX_DEPTH=12;
    static String lower(String s){return s==null?"":s.toLowerCase(Locale.ROOT);}
    static boolean privateName(String name){
        String n=lower(name);
        return n.matches(".*(?:account|credential|password|session|access.?token|refresh.?token|authlib|keystore|secret).*\\.(?:json|json5|txt|cfg|conf|ini|yaml|yml|toml|properties)(?:\\.gz)?");
    }
    static boolean privateDirectory(String name){
        return lower(name).matches(".*(?:^|[/_:])(?:accounts|account|credentials|sessions|secrets|screenshots|saves)(?:[/_:].*)?");
    }
    static boolean configName(String name){
        String n=lower(name);
        return n.equals("options.txt")||n.equals("optionsof.txt")||n.matches(".*\\.(?:json|json5|toml|yaml|yml|properties|cfg|conf|ini)");
    }
    static boolean accepts(String name,String directory){
        if(name==null||privateName(name)||privateDirectory(directory))return false;
        String n=lower(name),dir=lower(directory);
        if(n.endsWith(".jar")||n.endsWith(".zip")||n.endsWith(".log")||n.endsWith(".log.gz"))return true;
        if(configName(n))return n.equals("options.txt")||n.equals("optionsof.txt")||(!n.endsWith(".json")&&!n.endsWith(".json5"))||dir.matches(".*(?:^|[/_:])(?:config|configs)(?:[/_:].*)?");
        if(!n.endsWith(".txt")&&!n.endsWith(".txt.gz"))return false;
        return n.contains("log")||n.contains("crash")||n.contains("debug")||n.startsWith("launcher")||dir.matches(".*(?:^|[/_:])(?:logs|launcher_log|crash-reports)(?:[/_:].*)?");
    }
}
