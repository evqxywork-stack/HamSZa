package dev.modguard;

import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;
import java.util.regex.*;

/** Self-declared identity from an archive's exact root metadata entry, not proof of origin. */
public final class ModIdentity {
    public final String id, version, loader;
    private static final int MAX_BYTES=256*1024;
    private ModIdentity(String id,String version,String loader){this.id=id;this.version=version;this.loader=loader;}

    public static boolean isMetadata(String name){
        return "fabric.mod.json".equals(name)||"quilt.mod.json".equals(name)||
                "META-INF/mods.toml".equals(name)||"META-INF/neoforge.mods.toml".equals(name);
    }

    /** Caller must only submit metadata from the outermost JAR, never nested dependencies. */
    public static List<ModIdentity> parse(String name,byte[] metadata){
        if(!isMetadata(name)||metadata==null||metadata.length>MAX_BYTES)return Collections.emptyList();
        try{
            String s=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(metadata)).toString();
            if(s.startsWith("\uFEFF"))s=s.substring(1);
            List<ModIdentity> out=new ArrayList<>();
            if(name.endsWith(".json")){
                Object root=new Json(s).parse();
                if(!(root instanceof Map))return Collections.emptyList();
                Map<?,?> obj=(Map<?,?>)root;
                String loader="fabric";
                if(name.equals("quilt.mod.json")){
                    Object q=obj.get("quilt_loader");if(!(q instanceof Map))return Collections.emptyList();
                    obj=(Map<?,?>)q;loader="quilt";
                }
                add(out,obj.get("id"),obj.get("version"),loader);
            }else parseToml(s,name.contains("neoforge")?"neoforge":"forge",out);
            return Collections.unmodifiableList(out);
        }catch(CharacterCodingException|IllegalArgumentException ex){return Collections.emptyList();}
    }
    private static void add(List<ModIdentity> out,Object id,Object version,String loader){
        if(!(id instanceof String)||!(version instanceof String)||out.size()>=64)return;
        String i=(String)id,v=(String)version;
        if(!i.matches("[a-z][a-z0-9_-]{0,63}")||!v.matches("[A-Za-z0-9][A-Za-z0-9._+!~:-]{0,127}"))return;
        out.add(new ModIdentity(i,v,loader));
    }

    // Only literal modId/version assignments inside exact [[mods]] array tables.
    // Unknown TOML constructs are not interpreted as identity; placeholders aren't guessed.
    private static final Pattern ASSIGN=Pattern.compile("^(modId|version)\\s*=\\s*(?:\"([^\"\\\\]*)\"|'([^']*)')\\s*(?:#.*)?$");
    private static void parseToml(String s,String loader,List<ModIdentity>out){
        boolean mods=false;String id=null,ver=null,multiline=null;int complex=0;
        for(String raw:s.split("\\r?\\n",-1)){
            String l=raw.trim();
            if(multiline!=null){if(closingTriple(raw,multiline)>=0)multiline=null;continue;}
            if(l.isEmpty()||l.startsWith("#"))continue;
            if(complex==0&&l.startsWith("[")){
                if(mods)add(out,id,ver,loader);
                mods=l.matches("\\[\\[\\s*mods\\s*\\]\\]\\s*(?:#.*)?");
                id=null;ver=null;continue;
            }
            if(mods&&complex==0){
                Matcher m=ASSIGN.matcher(l);
                if(m.matches()){
                    String value=m.group(2)==null?m.group(3):m.group(2);
                    if(m.group(1).equals("modId")){if(id!=null)throw new IllegalArgumentException();id=value;}
                    else{if(ver!=null)throw new IllegalArgumentException();ver=value;}
                    continue;
                }
            }
            // Account for multiline strings and arrays before processing subsequent table headers.
            if(complex==0&&!l.contains("="))continue;
            for(int p=0;p<l.length();p++){
                char c=l.charAt(p);
                if(c=='#')break;
                if(c=='"'||c=='\''){
                    String trio=c=='"'?"\"\"\"":"'''";
                    if(l.startsWith(trio,p)){
                        int end=closingTriple(l.substring(p+3),trio);
                        if(end<0){multiline=trio;break;}
                        p+=end+5;continue;
                    }
                    for(p++;p<l.length();p++){if(c=='"'&&l.charAt(p)=='\\'){p++;continue;}if(l.charAt(p)==c)break;}
                }else if(c=='['||c=='{')complex++;
                else if(c==']'||c=='}')complex=Math.max(0,complex-1);
            }
        }
        if(multiline!=null||complex!=0)throw new IllegalArgumentException();
        if(mods)add(out,id,ver,loader);
    }
    private static int closingTriple(String line,String delim){
        int p=0;
        while((p=line.indexOf(delim,p))>=0){
            int slashes=0;
            if(delim.charAt(0)=='"')for(int i=p-1;i>=0&&line.charAt(i)=='\\';i--)slashes++;
            if((slashes&1)==0)return p;p+=3;
        }
        return -1;
    }

    /** Small strict JSON parser. Limits depth and token count, rejects duplicate object keys. */
    private static final class Json {
        final String s; int p,tokens;
        Json(String s){this.s=s;}
        Object parse(){Object result=value(0);ws();if(p!=s.length())bad();return result;}
        void ws(){while(p<s.length()&&" \t\r\n".indexOf(s.charAt(p))>=0)p++;}
        void bad(){throw new IllegalArgumentException("Invalid metadata JSON");}
        boolean take(char c){ws();if(p<s.length()&&s.charAt(p)==c){p++;return true;}return false;}
        Object value(int depth){
            if(depth>32||++tokens>20000)bad();ws();if(p>=s.length())bad();
            char c=s.charAt(p);
            if(c=='{'){
                p++;Map<String,Object> map=new LinkedHashMap<>();
                if(take('}'))return map;
                do{ws();String key=str();if(map.containsKey(key)||!take(':'))bad();map.put(key,value(depth+1));}while(take(','));
                if(!take('}'))bad();return map;
            }
            if(c=='['){
                p++;List<Object> list=new ArrayList<>();
                if(take(']'))return list;
                do{list.add(value(depth+1));}while(take(','));
                if(!take(']'))bad();return list;
            }
            if(c=='"')return str();
            if(s.startsWith("true",p)){p+=4;return Boolean.TRUE;}
            if(s.startsWith("false",p)){p+=5;return Boolean.FALSE;}
            if(s.startsWith("null",p)){p+=4;return null;}
            if(c=='-')p++;
            if(p>=s.length())bad();
            if(s.charAt(p)=='0')p++;
            else{if(s.charAt(p)<'1'||s.charAt(p)>'9')bad();digits();}
            if(p<s.length()&&s.charAt(p)=='.'){p++;digits();}
            if(p<s.length()&&(s.charAt(p)=='e'||s.charAt(p)=='E')){p++;if(p<s.length()&&(s.charAt(p)=='+'||s.charAt(p)=='-'))p++;digits();}
            return Boolean.FALSE; // Numeric data cannot be a mod identity.
        }
        void digits(){int start=p;while(p<s.length()&&s.charAt(p)>='0'&&s.charAt(p)<='9')p++;if(p==start)bad();}
        String str(){
            if(p>=s.length()||s.charAt(p++)!='"')bad();
            StringBuilder b=new StringBuilder();
            while(p<s.length()){
                char c=s.charAt(p++);
                if(c=='"')return b.toString();
                if(c<32)bad();
                if(c=='\\'){
                    if(p>=s.length())bad();c=s.charAt(p++);
                    switch(c){
                        case '"':case '\\':case '/':break;
                        case 'b':c='\b';break;case 'f':c='\f';break;case 'r':c='\r';break;
                        case 'n':c='\n';break;case 't':c='\t';break;
                        case 'u':
                            int n=0;if(p+4>s.length())bad();
                            for(int i=0;i<4;i++){char h=s.charAt(p++);int a=Character.digit(h,16);if(a<0||h>127)bad();n=(n<<4)|a;}
                            c=(char)n;break;
                        default:bad();
                    }
                }
                b.append(c);
            }
            bad();return "";
        }
    }
}
