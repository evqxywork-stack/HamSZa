package dev.modguard;

import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.nio.file.Files;
import java.util.*;

/** Static, bounded parsing of explicit boolean settings. Never evaluates input. */
final class ConfigScanner {
    static final int MAX_BYTES = 256*1024;
    private static final int MAX_DEPTH=40, MAX_NODES=24000, MAX_LINES=24000;
    private static final Set<String> KEYS=new HashSet<>(Arrays.asList(
            "killaura","triggerbot","aimassist","silentaim","autoclicker","autototem","xray","freecam","reachhack","velocityhack","reachmodifier","triggerassist","autoblock","autocrystal","packetfly"));
    private static final Set<String> NAME_KEYS=new HashSet<>(Arrays.asList("name","module","modulename","id","feature"));
    private static final Set<String> ENABLED_KEYS=new HashSet<>(Arrays.asList("enabled","active","toggled"));
    private static final String LABEL="Possible cheat-related config setting";

    static void scan(File file,Scanner.Result r)throws IOException {
        r.format="TEXT CONFIG";
        if(r.bytes>MAX_BYTES || file.length()>MAX_BYTES){r.warn("Config exceeds 256 KiB inspection limit");return;}
        byte[] bytes=Files.readAllBytes(file.toPath());
        if(bytes.length>MAX_BYTES){r.warn("Config exceeds 256 KiB inspection limit");return;}
        String content;
        try {
            content=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        } catch(CharacterCodingException e){r.warn("Config is not valid UTF-8");return;}
        for(int i=0;i<content.length();i++){
            char c=content.charAt(i);
            if(c<32&&c!='\t'&&c!='\n'&&c!='\r'){r.warn("Config contains opaque or binary data");return;}
        }
        if(content.startsWith("\uFEFF")) content=content.substring(1);
        r.inspectedBytes=bytes.length;
        String name=FolderPolicy.lower(r.name);
        try {
            Node root;
            if(name.endsWith(".json")||name.endsWith(".json5"))root=new Json(content,name.endsWith(".json5")).parse();
            else if(name.endsWith(".yaml")||name.endsWith(".yml"))root=new Yaml(content).parse();
            else root=new Flat(content,name.endsWith(".toml"),name.endsWith(".properties")).parse();
            validateDepth(root,0);
            inspect(root,"",r);
            String base=name.replaceFirst("\\.(json5?|toml|yaml|yml|properties|cfg|conf|ini)$","");
            if(Arrays.asList("perfectreach","reachhack","triggerbot","killaura","silentaim","autoclicker").contains(normalized(base)))
                r.finding("Config filename: review suggested",1,"Filename resembles a combat modification; inspect its actual values and origin. Name alone does not establish a cheat.");
        } catch(ParseFailure invalid){
            r.warn("Config structure is malformed, unsupported, or exceeds inspection limits; no setting evidence inferred.");
        }
    }

    private static class ParseFailure extends IOException {}
    private static void fail()throws ParseFailure {throw new ParseFailure();}
    private static void cancel()throws InterruptedIOException {
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelled");
    }
    private static String normalized(String s){
        if(s==null||s.length()>80)return "";
        StringBuilder b=new StringBuilder();
        for(char c:s.toLowerCase(Locale.ROOT).toCharArray()){
            if(c==' '||c=='_'||c=='.'||c=='-')continue;
            if(c<'a'||c>'z')return "";
            b.append(c);
        }
        return b.toString();
    }

    private static final class Node {
        final int line;
        Map<String,Node> map;
        List<Node> array;
        String text;
        boolean yes;
        Node(int line){this.line=line;}
        void put(String key,Node value)throws IOException {
            if(map==null||map.containsKey(key))fail();
            map.put(key,value);
        }
    }

    private abstract static class Parser {
        int count;
        Node node(int line)throws IOException{
            cancel();
            if(++count>MAX_NODES)fail();
            return new Node(line);
        }
        Node object(int line)throws IOException{Node n=node(line);n.map=new LinkedHashMap<>();return n;}
        Node array(int line)throws IOException{Node n=node(line);n.array=new ArrayList<>();return n;}
        void depth(int depth)throws IOException{if(depth>MAX_DEPTH)fail();}
    }
    private static void validateDepth(Node node,int depth)throws IOException{
        cancel();
        if(depth>MAX_DEPTH)fail();
        if(node.array!=null)for(Node child:node.array)validateDepth(child,depth+1);
        if(node.map!=null)for(Node child:node.map.values())validateDepth(child,depth+1);
    }
    private static void inspect(Node node,String parent,Scanner.Result r)throws IOException{
        cancel();
        if(node.array!=null){for(Node n:node.array)inspect(n,parent,r);return;}
        if(node.map==null)return;
        Set<String> named=new LinkedHashSet<>();
        if(KEYS.contains(parent))named.add(parent);
        int enabled=-1;
        boolean conflicting=false;
        for(Map.Entry<String,Node> e:node.map.entrySet()){
            String key=normalized(e.getKey()); Node child=e.getValue();
            if(KEYS.contains(key)&&child.yes)finding(r,key,child.line);
            if(NAME_KEYS.contains(key)&&child.text!=null&&KEYS.contains(normalized(child.text)))named.add(normalized(child.text));
            if(ENABLED_KEYS.contains(key)){
                if(child.yes)enabled=child.line;else conflicting=true;
            }
        }
        if(enabled>0&&!conflicting)for(String key:named)finding(r,key,enabled);
        for(Map.Entry<String,Node> e:node.map.entrySet())inspect(e.getValue(),normalized(e.getKey()),r);
    }
    private static void finding(Scanner.Result r,String key,int line){
        r.finding(LABEL,1,"Line "+line+": explicit enabled setting for "+key+". Verify context; this does not prove a feature was used.");
    }

    private static final class Json extends Parser {
        final String s; final boolean json5; int p,line=1;
        Json(String s,boolean json5){this.s=s;this.json5=json5;}
        Node parse()throws IOException {
            Node result=value(0);ws();if(p!=s.length()||(result.map==null&&result.array==null))fail();return result;
        }
        void ws()throws IOException{
            while(p<s.length()){
                char c=s.charAt(p);
                if(c=='\n'){line++;p++;continue;}
                if(c==' '||c=='\t'||c=='\r'){p++;continue;}
                if(json5&&s.startsWith("//",p)){while(p<s.length()&&s.charAt(p)!='\n')p++;continue;}
                if(json5&&s.startsWith("/*",p)){
                    int end=s.indexOf("*/",p+2);if(end<0)fail();
                    while(p<end+2){if(s.charAt(p++)=='\n')line++;}continue;
                }
                break;
            }
            if(line>MAX_LINES)fail();
        }
        boolean take(char c){if(p<s.length()&&s.charAt(p)==c){p++;return true;}return false;}
        void expect(char c)throws IOException{if(!take(c))fail();}
        Node value(int d)throws IOException{
            depth(d);ws();if(p>=s.length())fail();int start=line;char c=s.charAt(p);
            if(take('{')){
                Node n=object(start);ws();if(take('}'))return n;
                while(true){ws();String key=key();ws();expect(':');n.put(key,value(d+1));ws();if(take('}'))return n;expect(',');ws();if(json5&&take('}'))return n;}
            }
            if(take('[')){
                Node n=array(start);ws();if(take(']'))return n;
                while(true){n.array.add(value(d+1));ws();if(take(']'))return n;expect(',');ws();if(json5&&take(']'))return n;}
            }
            Node n=node(start);
            if(c=='"'||json5&&c==39){n.text=string();return n;}
            if(s.startsWith("true",p)){p+=4;n.yes=true;return n;}
            if(s.startsWith("false",p)){p+=5;return n;}
            if(s.startsWith("null",p)){p+=4;return n;}
            if(take('-')){}
            int before=p;
            if(take('0')){}else{
                if(p>=s.length()||s.charAt(p)<'1'||s.charAt(p)>'9')fail();
                digits();
            }
            if(p==before)fail();
            if(take('.')){before=p;digits();if(before==p)fail();}
            if(take('e')||take('E')){if(!take('+'))take('-');before=p;digits();if(before==p)fail();}
            return n;
        }
        void digits(){while(p<s.length()&&s.charAt(p)>='0'&&s.charAt(p)<='9')p++;}
        String key()throws IOException{
            if(p>=s.length())fail();
            char c=s.charAt(p);
            if(c=='"'||json5&&c==39)return string();
            if(!json5||!(Character.isLetter(c)||c=='_'||c=='$'))fail();
            int start=p++;
            while(p<s.length()){
                c=s.charAt(p);if(!(Character.isLetterOrDigit(c)||c=='_'||c=='$'))break;p++;
            }
            return s.substring(start,p);
        }
        String string()throws IOException{
            if(p>=s.length())fail();char quote=s.charAt(p++);
            if(quote!='"'&&(!json5||quote!=39))fail();
            StringBuilder b=new StringBuilder();
            while(p<s.length()){
                char c=s.charAt(p++);
                if(c==quote)return b.toString();
                if(c<32)fail();
                if(c=='\\'){
                    if(p>=s.length())fail();
                    char esc=s.charAt(p++);
                    switch(esc){
                        case 39:if(!json5)fail();c=esc;break;
                        case '"':case '\\':case '/':c=esc;break;
                        case 'b':c='\b';break;case 'f':c='\f';break;case 'n':c='\n';break;case 'r':c='\r';break;case 't':c='\t';break;
                        case 'u':
                            int v=0;
                            for(int i=0;i<4;i++){if(p>=s.length())fail(); char h=s.charAt(p++);int a=Character.digit(h,16);if(a<0||h>127)fail();v=v*16+a;}
                            c=(char)v;break;
                        default: fail();
                    }
                }
                b.append(c);
            }
            fail();return "";
        }
    }

    // The line-oriented grammars deliberately accept only conservative, unambiguous subsets.
    // Unknown structural constructs invalidate the scan rather than silently treating text as settings.
    private abstract static class Lines extends Parser {
        final List<Line> lines=new ArrayList<>();
        Lines(String content,boolean yaml,boolean props)throws IOException{
            String[] split=content.split("\\r?\\n",-1);
            if(split.length>MAX_LINES)fail();
            for(int i=0;i<split.length;i++){
                cancel();
                String raw=split[i];
                if(raw.indexOf('\r')>=0)fail();
                int indent=0;
                while(indent<raw.length()&&raw.charAt(indent)==' ')indent++;
                if(yaml&&indent<raw.length()&&raw.charAt(indent)=='\t')fail();
                String trimmed=stripComment(raw.trim(),yaml,props).trim();
                if(!trimmed.isEmpty())lines.add(new Line(i+1,indent,trimmed));
            }
        }
        static class Line {
            final int number,indent;final String value;
            Line(int number,int indent,String value){this.number=number;this.indent=indent;this.value=value;}
        }
        static String stripComment(String s,boolean yaml,boolean props)throws IOException{
            if(s.startsWith("#")||(!yaml&&(s.startsWith(";")||props&&s.startsWith("!"))))return "";
            char quote=0;
            for(int i=0;i<s.length();i++){
                char c=s.charAt(i);
                if(c=='\\'&&quote=='"'){i++;continue;}
                if(quote!=0){if(c==quote)quote=0;continue;}
                if(c=='"'||c=='\''){quote=c;continue;}
                if(!props&&(c=='#'||(!yaml&&c==';'))&&(i==0||Character.isWhitespace(s.charAt(i-1))))return s.substring(0,i);
            }
            if(quote!=0)fail();
            return s;
        }
        static int delimiter(String s,boolean colonOnly)throws IOException {
            char quote=0;
            for(int i=0;i<s.length();i++){
                char c=s.charAt(i);if(c=='\\'&&quote=='"'){i++;continue;}
                if(quote!=0){if(c==quote)quote=0;continue;}
                if(c=='"'||c=='\''){quote=c;continue;}
                if(c==':'||(!colonOnly&&c=='='))return i;
            }
            fail();return -1;
        }
        static String key(String s)throws IOException{
            s=s.trim();if(s.isEmpty()||s.length()>256)fail();
            if(s.charAt(0)=='"'||s.charAt(0)=='\''){
                char q=s.charAt(0);if(s.length()<2||s.charAt(s.length()-1)!=q)fail();
                s=s.substring(1,s.length()-1);if(s.indexOf(q)>=0||s.indexOf('\\')>=0)fail();
            }else if(!s.matches("[a-zA-Z0-9_ .-]+"))fail();
            if(s.isEmpty())fail();return s;
        }
        Node scalar(String token,int line,boolean yaml)throws IOException{
            Node n=node(line);token=token.trim();
            if(token.equals("true")){n.yes=true;return n;}
            // False and null deliberately do not match. Bare strings are permitted only as possible names.
            if(token.isEmpty())return n;
            if(token.startsWith("[")||token.startsWith("{")||token.startsWith("&")||token.startsWith("*")
                    ||token.startsWith("!")||token.startsWith("|")||token.startsWith(">")||token.startsWith("\"\"\"")
                    ||token.startsWith("'''")||token.endsWith("\\"))fail();
            if(token.charAt(0)=='"'||token.charAt(0)=='\''){
                char q=token.charAt(0);if(token.length()<2||token.charAt(token.length()-1)!=q)fail();
                String raw=token.substring(1,token.length()-1);
                // No partial decoding of escapes/quote styles from other syntax dialects.
                if(raw.indexOf(q)>=0||raw.indexOf('\\')>=0)fail();
                n.text=raw;
            }else{
                if(yaml && (token.contains(": ")||token.startsWith("- ")||token.contains(" #")))fail();
                n.text=token;
            }
            return n;
        }
    }
    private static final class Flat extends Lines {
        final boolean toml,props;
        Flat(String content,boolean toml,boolean props)throws IOException{super(content,false,props);this.toml=toml;this.props=props;}
        Node parse()throws IOException{
            Node root=object(1),scope=root;
            Set<String> sections=new HashSet<>();
            for(Line line:lines){
                cancel();String s=line.value;
                if(s.startsWith("[")){
                    if(props||s.startsWith("[[")||!s.endsWith("]"))fail();
                    String section=s.substring(1,s.length()-1).trim();
                    if(!sections.add(section))fail();
                    scope=path(root,section,line.number);
                    continue;
                }
                int sep;
                int valueStart;
                if(props){
                    sep=0;
                    while(sep<s.length()&&s.charAt(sep)!='='&&s.charAt(sep)!=':'&&!Character.isWhitespace(s.charAt(sep)))sep++;
                    if(sep==0)fail();
                    valueStart=sep;
                    while(valueStart<s.length()&&Character.isWhitespace(s.charAt(valueStart)))valueStart++;
                    if(valueStart<s.length()&&(s.charAt(valueStart)=='='||s.charAt(valueStart)==':'))valueStart++;
                }else{sep=delimiter(s,false);valueStart=sep+1;}
                if(toml&&s.charAt(sep)!='=')fail();
                String k=s.substring(0,sep).trim();
                String value=s.substring(valueStart).trim();
                if(toml&&!tomlScalar(value))fail();
                if(value.isEmpty()&&toml)fail();
                Node dest=scope;
                if(k.indexOf('.')>=0&&!KEYS.contains(normalized(k))&&!k.startsWith("\"")&&!k.startsWith("'")){
                    int dot=k.lastIndexOf('.');
                    dest=path(scope,k.substring(0,dot),line.number);
                    k=k.substring(dot+1);
                }
                Node parsed=scalar(value,line.number,false);
                // Java properties do not use quote characters as string delimiters.
                if(props&&(value.startsWith("\"")||value.startsWith("'")))parsed.text=value;
                dest.put(key(k),parsed);
            }
            return root;
        }
        // Deliberately narrow TOML subset: strings, booleans, and basic decimal numbers.
        // Do not infer named modules from malformed bare TOML words.
        boolean tomlScalar(String value){
            return value.equals("true")||value.equals("false")||value.startsWith("\"")||value.startsWith("'")
                    ||value.matches("[+-]?(?:0|[1-9][0-9]*)(?:[.][0-9]+)?(?:[eE][+-]?[0-9]+)?");
        }
        Node path(Node root,String path,int line)throws IOException{
            String[] parts=path.split("\\.",-1);depth(parts.length);
            Node node=root;
            for(String part:parts){
                String k=key(part);
                if(node.map==null)fail();
                Node child=node.map.get(k);
                if(child==null){child=object(line);node.put(k,child);}
                if(child.map==null)fail();
                node=child;
            }
            return node;
        }
    }
    private static final class Yaml extends Lines {
        int index;
        Yaml(String content)throws IOException{super(content,true,false);}
        Node parse()throws IOException{
            if(lines.isEmpty())return object(1);
            if(lines.get(0).indent!=0)fail();
            Node root=block(0,0);
            if(index!=lines.size())fail();
            return root;
        }
        Node block(int indent,int d)throws IOException{
            depth(d);Line first=lines.get(index);
            if(first.indent!=indent)fail();
            boolean sequence=first.value.startsWith("- ");
            Node out=sequence?array(first.number):object(first.number);
            while(index<lines.size()){
                cancel();Line line=lines.get(index);
                if(line.indent<indent)break;
                if(line.indent!=indent)fail();
                index++;
                if(sequence){
                    if(!line.value.startsWith("- "))fail();
                    String item=line.value.substring(2);
                    // Only mapping-form sequence items; scalar sequences are not cheat settings,
                    // and flow syntax / aliases / unsupported entries are never interpreted.
                    Node entry=object(line.number);
                    int itemIndent=indent+2;
                    pair(entry,item,line.number,itemIndent,d+1);
                    while(index<lines.size()&&lines.get(index).indent>indent){
                        Line sibling=lines.get(index);
                        if(sibling.indent!=itemIndent||sibling.value.startsWith("- "))fail();
                        index++;pair(entry,sibling.value,sibling.number,itemIndent,d+1);
                    }
                    out.array.add(entry);
                }else {
                    if(line.value.startsWith("- "))fail();
                    pair(out,line.value,line.number,indent,d);
                }
            }
            return out;
        }
        void pair(Node dest,String value,int line,int indent,int d)throws IOException{
            int sep=delimiter(value,true);
            if(sep+1<value.length()&&!Character.isWhitespace(value.charAt(sep+1)))fail();
            String k=key(value.substring(0,sep));
            String v=value.substring(sep+1).trim();
            Node child;
            if(v.isEmpty()&&index<lines.size()&&lines.get(index).indent>indent)child=block(lines.get(index).indent,d+1);
            else child=scalar(v,line,true);
            dest.put(k,child);
        }
    }
}
