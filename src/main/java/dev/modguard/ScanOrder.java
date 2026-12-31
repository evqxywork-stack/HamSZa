package dev.modguard;

import java.util.*;

/** Discover first, then budget and order. The order never uses a file's contents as a verdict. */
final class ScanOrder {
    static final class Candidate<T> {
        final T item;
        final String name;
        final long modified;
        final boolean explicit;
        Candidate(T item,String name,long modified,boolean explicit){
            this.item=item;this.name=name;this.modified=modified;this.explicit=explicit;
        }
    }
    static int priority(String name){
        String n=FolderPolicy.lower(name);
        if(n.endsWith(".jar"))return 0;
        if(n.endsWith(".zip"))return 1;
        if(n.equals("latest.log")||n.equals("debug.log")||n.equals("latestlog.txt")
            ||n.startsWith("launcher")&&(n.endsWith(".log")||n.endsWith(".txt")))return 2;
        if(n.endsWith(".log")||n.endsWith(".txt")&&!FolderPolicy.configName(n))return 3;
        if(FolderPolicy.configName(n))return 4;
        if(n.endsWith(".gz"))return 5;
        return 6;
    }
    static int directoryPriority(String name){
        String n=FolderPolicy.lower(name);
        if(n.equals("mods"))return 0;
        if(n.equals("logs")||n.equals("launcher_log")||n.equals("crash-reports"))return 1;
        if(n.equals("config")||n.equals("configs"))return 2;
        return 3;
    }
    static <T> List<Candidate<T>> ordered(Collection<Candidate<T>> candidates){
        List<Candidate<T>> sorted=new ArrayList<>(candidates);
        sorted.sort(Comparator.comparingInt((Candidate<T> c)->c.explicit?0:1)
            .thenComparingInt(c->priority(c.name))
            .thenComparing(Comparator.comparingLong((Candidate<T> c)->c.modified).reversed())
            .thenComparing(c->FolderPolicy.lower(c.name),Comparator.reverseOrder()));
        return sorted;
    }
    private ScanOrder(){}
}
