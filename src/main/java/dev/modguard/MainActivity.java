package dev.modguard;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MainActivity extends Activity {
    private static final int PICK=11,TREE=12,REPORT=13,ADD_TREE=14,PACK=15;
    private static final int MAX_FOLDERS=FolderPolicy.MAX_FOLDERS,MAX_FILES=FolderPolicy.MAX_FILES,MAX_VISITED=FolderPolicy.MAX_VISITED;
    private static final int BG=0xff101010,SURFACE=0xff202020,TEXT=0xfff2f2f2,SUB=0xffb0b0b0,ACCENT=0xfff0f0f0,AMBER=0xffd9b786,RED=0xffe19a9a;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final List<Scanner.Result> results=new ArrayList<>();
    private final AtomicBoolean cancelled=new AtomicBoolean();
    private LinearLayout list,root;private TextView summary,reviewSummary,familySummary,logGroupSummary,status,folderState,packState;private final ScrollView[] pages=new ScrollView[3];private final Button[] tabs=new Button[3];private int currentPage=0,resultFilter=0;private Spinner filters;private ProgressBar progress;
    private Button pick,folder,export,cancel,packButton,reviewButton,coverageButton,historyButton,casesButton,openReview;private boolean running,packBusy;private volatile Thread scanThread;
    private CoverageAudit lastAudit;
    private FolderSnapshot lastSnapshot; private Map<String,String> lastSnapshotNames=Collections.emptyMap(); private String lastChangeDetails="";
    private String lastComparison="No folder scan yet";
    private byte[] snapshotSecret; private boolean selectionCapped;
    private String pendingReport; private DetectionPack activePack; private String packWarning="";
    @Override public void onCreate(Bundle b){
        super.onCreate(b);loadActivePack();getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        root=vertical();root.setBackgroundColor(BG);root.setPadding(dp(16),dp(10),dp(16),dp(8));setContentView(root);
        LinearLayout header=row();
        ImageView icon=new ImageView(this);icon.setImageResource(dev.modguard.R.drawable.ic_guard);
        header.addView(icon,new LinearLayout.LayoutParams(dp(36),dp(36)));
        LinearLayout titles=vertical();titles.setPadding(dp(10),0,0,0);
        titles.addView(label(Brand.NAME,22,TEXT,true));titles.addView(label("Minecraft Java · "+Brand.VERSION,12,SUB,false));
        header.addView(titles,new LinearLayout.LayoutParams(0,-2,1));
        TextView offline=label("Offline",12,SUB,false);offline.setPadding(dp(8),dp(6),dp(8),dp(6));offline.setBackground(bg(0xff191919,6));header.addView(offline);root.addView(header);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setIndeterminate(true);progress.setVisibility(View.GONE);top(root,progress,5);
        status=label("Select the game files you have permission to inspect.",12,SUB,false);status.setMaxLines(3);top(root,status,5);
        FrameLayout body=new FrameLayout(this);LinearLayout.LayoutParams bodyParams=new LinearLayout.LayoutParams(-1,0,1);bodyParams.topMargin=dp(12);root.addView(body,bodyParams);
        LinearLayout[] content=new LinearLayout[3];
        for(int i=0;i<3;i++){pages[i]=new ScrollView(this);pages[i].setFillViewport(false);content[i]=vertical();content[i].setPadding(0,0,0,dp(8));pages[i].addView(content[i]);body.addView(pages[i],new FrameLayout.LayoutParams(-1,-1));}
        LinearLayout scan=content[0],review=content[1],tools=content[2];
        scan.addView(label("New scan",23,TEXT,true));
        top(scan,label("Inspect mods, logs and configs locally.",14,SUB,false),5);
        LinearLayout actions=row();pick=button("Select files",ACCENT,0xff101010);folder=button("Select folders",SURFACE,TEXT);
        actions.addView(pick,new LinearLayout.LayoutParams(0,dp(50),1));LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(0,dp(50),1);fp.leftMargin=dp(8);actions.addView(folder,fp);top(scan,actions,16);
        pick.setOnClickListener(v->chooseFiles());folder.setOnClickListener(v->showFolders());
        folderState=label("",12,SUB,false);top(scan,folderState,8);updateFolderState();
        Button access=button("Can't access a game folder?",SURFACE,TEXT);top(scan,access,10);access.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Access to game folders").setMessage("If Android blocks Android/data, use the launcher's export feature or an authorized file manager to COPY relevant mods, config, logs and crash reports to Documents/HamSZa-Review. Preserve originals. Do not copy accounts, passwords, session files or unrelated data. Then choose the exported folder.").setPositiveButton("Close",null).show());
        top(scan,label("LAST SCAN",12,SUB,true),22);
        summary=label("No scan yet",15,TEXT,true);summary.setPadding(dp(13),dp(13),dp(13),dp(13));summary.setBackground(bg(SURFACE,8));top(scan,summary,7);
        LinearLayout scanActions=row();openReview=button("Open results",ACCENT,0xff101010);cancel=button("Stop",SURFACE,TEXT);
        scanActions.addView(openReview,new LinearLayout.LayoutParams(0,dp(44),1));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(44),.6f);cp.leftMargin=dp(8);scanActions.addView(cancel,cp);top(scan,scanActions,8);
        openReview.setOnClickListener(v->showPage(1));openReview.setEnabled(false);cancel.setEnabled(false);cancel.setOnClickListener(v->{cancelled.set(true);Thread t=scanThread;if(t!=null)t.interrupt();status.setText("Stopping scan…");cancel.setEnabled(false);});
        top(scan,label("Consent required. A file match or log trace alone does not establish that a player cheated.",12,SUB,false),13);

        review.addView(label("Results",23,TEXT,true));
        reviewSummary=label("No scan yet",14,TEXT,true);reviewSummary.setPadding(dp(12),dp(12),dp(12),dp(12));reviewSummary.setBackground(bg(SURFACE,8));top(review,reviewSummary,8);
        LinearLayout evidencePanel=vertical();evidencePanel.setPadding(dp(12),dp(10),dp(12),dp(10));evidencePanel.setBackground(buttonBackground(SURFACE,8));evidencePanel.setClickable(true);evidencePanel.setFocusable(true);
        evidencePanel.addView(label("Evidence overview  ›",14,TEXT,true));
        familySummary=label("Run a scan to compare selected archives, logs and configs.",12,SUB,false);top(evidencePanel,familySummary,5);top(review,evidencePanel,8);
        evidencePanel.setOnClickListener(v->{String detail=EvidenceCorrelation.report(new ArrayList<>(results));new AlertDialog.Builder(this).setTitle("Cross-source evidence").setView(scrollText(detail.isEmpty()?"No cross-source indicators recorded.":detail)).setPositiveButton("Close",null).show();});
        LinearLayout logPanel=vertical();logPanel.setPadding(dp(12),dp(10),dp(12),dp(10));logPanel.setBackground(buttonBackground(SURFACE,8));logPanel.setClickable(true);logPanel.setFocusable(true);
        logPanel.addView(label("Grouped log findings  ›",14,TEXT,true));
        logGroupSummary=label("Run a scan to group repeated log observations.",12,SUB,false);top(logPanel,logGroupSummary,5);top(review,logPanel,8);
        logPanel.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Grouped log findings").setView(scrollText(running?"Wait until the scan finishes.":LogFindingGroups.report(new ArrayList<>(results)))).setPositiveButton("Close",null).show());
        coverageButton=button("Coverage",SURFACE,TEXT);reviewButton=button("Full report",SURFACE,TEXT);export=button("Export",ACCENT,0xff101010);
        LinearLayout reviewActions=row();
        for(Button b2:new Button[]{coverageButton,reviewButton,export}){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(44),1);if(b2!=coverageButton)lp.leftMargin=dp(6);reviewActions.addView(b2,lp);b2.setEnabled(false);}
        top(review,reviewActions,8);coverageButton.setOnClickListener(v->showCoverage());reviewButton.setOnClickListener(v->reviewBatch());export.setOnClickListener(v->export());
        top(review,label("Show",12,SUB,true),14);
        filters=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"All files","Known matches / family","Needs review","Incomplete / unreadable","No indicators","Log files","Review archives / configs"});
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);filters.setAdapter(adapter);filters.setBackground(bg(SURFACE,7));filters.setPadding(dp(10),0,dp(8),0);top(review,filters,5);
        list=vertical();top(review,list,6);renderResults();
        filters.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){resultFilter=pos;renderResults();}public void onNothingSelected(android.widget.AdapterView<?> p){}});
        top(review,label("Evidence levels are not probabilities. Review context and incomplete coverage before sharing.",12,SUB,false),12);

        tools.addView(label("Review tools",23,TEXT,true));
        top(tools,label("Local records and offline rules",14,SUB,false),6);
        historyButton=toolRow(tools,"Folder history","Compare last scan with previous inventory or saved baseline.",()->showHistory());
        casesButton=toolRow(tools,"Moderator cases","Consent checklist, saved reports and export.",()->showCases());
        packButton=toolRow(tools,"Detection rules","View or import a signed offline rule pack.",()->showPackDialog());
        packState=label("",12,SUB,false);top(tools,packState,6);refreshPackState();
        toolRow(tools,"Evidence levels","How to interpret results without false accusations.",()->new AlertDialog.Builder(this).setTitle("Understand evidence").setMessage("Exact reference artifact: bytes match a known reference, possibly nested.\n\nStrong identity evidence: recognizable signatures, not exact bytes.\n\nContextual review: independent or contextual indicators merit review. Limited signal: requires corroboration.\n\nCoverage is separate: incomplete analysis does not mean clean. Repeated logs do not increase evidence strength.\n\nNo recorded evidence is not proof of safety. No result alone proves cheating.").setPositiveButton("Close",null).show());
        toolRow(tools,"Privacy","No network or privileged access. What stays on device.",()->new AlertDialog.Builder(this).setTitle("Privacy").setMessage("Only selected files and authorized folders are read. HamSZa has no INTERNET permission, never runs scanned code, and does not upload data. Saved snapshots, cases and folders remain local. Reports can include file names and metadata; review before sharing.").setPositiveButton("Close",null).show());

        LinearLayout nav=row();String[] navLabels={"Scan","Results","Tools"};
        for(int i=0;i<3;i++){final int index=i;tabs[i]=button(navLabels[i],SURFACE,TEXT);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);if(i>0)lp.leftMargin=dp(6);nav.addView(tabs[i],lp);tabs[i].setOnClickListener(v->showPage(index));}
        top(root,nav,8);showPage(0);
        cleanupCache();
        if(b==null&&folderPrefs().getBoolean("auto",false)){
            List<Uri> saved=savedFolders();
            if(!saved.isEmpty())root.post(()->{if(!running&&!packBusy)startScanTrees(new ArrayList<>(),saved);});
        }
    }
    private void showPage(int page){
        currentPage=page;
        for(int i=0;i<pages.length;i++){pages[i].setVisibility(i==page?View.VISIBLE:View.GONE);tabs[i].setTextColor(i==page?ACCENT:SUB);tabs[i].setBackground(buttonBackground(i==page?0xff333333:SURFACE,8));tabs[i].setSelected(i==page);}
    }
    private Button toolRow(LinearLayout parent,String title,String desc,Runnable action){
        LinearLayout panel=vertical();panel.setPadding(dp(12),dp(10),dp(12),dp(9));panel.setBackground(bg(SURFACE,8));
        Button b=button(title+"  ›",SURFACE,TEXT);b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);b.setPadding(0,0,0,0);panel.addView(b,new LinearLayout.LayoutParams(-1,dp(42)));b.setOnClickListener(v->action.run());
        top(panel,label(desc,12,SUB,false),0);top(parent,panel,9);return b;
    }
    private File importedPackFile(){return new File(getFilesDir(),"detection-pack.mgpack");}
    private android.content.SharedPreferences packPrefs(){return getSharedPreferences("detection_pack",MODE_PRIVATE);}
    private static byte[] readPack(InputStream in)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;
        while((n=in.read(b))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelled");if(n==0)continue;if(out.size()+n>DetectionPack.MAX_BYTES)throw new IOException("Detection pack too large");out.write(b,0,n);}
        return out.toByteArray();
    }
    private void loadActivePack(){
        activePack=Scanner.builtinPack();packWarning="";
        int floor=Math.max(DetectionPack.BUILTIN_REVISION,packPrefs().getInt("highest_revision",DetectionPack.BUILTIN_REVISION));
        android.util.AtomicFile file=new android.util.AtomicFile(importedPackFile());
        try(InputStream in=file.openRead()){
            DetectionPack p=DetectionPack.load(readPack(in),floor);
            if(p.revision<activePack.revision)throw new IOException("Older than bundled pack");
            activePack=p;packPrefs().edit().putInt("highest_revision",Math.max(floor,p.revision)).apply();
        }catch(FileNotFoundException ex){if(floor>activePack.revision)packWarning="Saved pack unavailable; bundled rules active";}
        catch(Exception ex){packWarning="Saved pack rejected; bundled rules active";}
    }
    private String packVersion(){return "Revision "+activePack.revision+" — "+activePack.source;}
    private String scannedPackVersion="Not scanned yet";
    private void refreshPackState(){if(packState!=null){packState.setText("Signed detection pack: r"+activePack.revision+" · "+activePack.entries.size()+" entries"+(packWarning.isEmpty()?"":" · "+packWarning));packState.setTextColor(packWarning.isEmpty()?SUB:AMBER);}}
    private void showPackDialog(){
        String detail="Active revision: "+activePack.revision+"\nSource: "+activePack.source+"\nSigned hash entries: "+activePack.entries.size()+"\n\nDetection packs are local, signed data files. They cannot execute code. The built-in structural rules remain active. Import only a newer pack issued by the project’s trusted rule-pack issuer. Files and reports stay on the device.";
        if(!packWarning.isEmpty())detail+="\n\n"+packWarning;
        new AlertDialog.Builder(this).setTitle("Detection packs").setMessage(detail).setPositiveButton("Import pack",(d,w)->choosePack()).setNegativeButton("Close",null).show();
    }
    private void choosePack(){
        if(running||packBusy)return;
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);
        try{startActivityForResult(i,PACK);}catch(ActivityNotFoundException ex){Toast.makeText(this,"No file picker available",Toast.LENGTH_LONG).show();}
    }
    private void setPackBusy(boolean busy){
        packBusy=busy;pick.setEnabled(!busy&&!running);folder.setEnabled(!busy&&!running);packButton.setEnabled(!busy&&!running);if(casesButton!=null)casesButton.setEnabled(!busy&&!running);if(historyButton!=null)historyButton.setEnabled(!busy&&!running);if(coverageButton!=null)coverageButton.setEnabled(!busy&&!running&&lastAudit!=null);
    }
    private void importPack(Uri uri){
        if(running||packBusy)return;setPackBusy(true);status.setText("Verifying detection pack…");
        int floor=Math.max(activePack.revision+1,packPrefs().getInt("highest_revision",DetectionPack.BUILTIN_REVISION));
        worker.execute(()->{
            try(InputStream in=getContentResolver().openInputStream(uri)){
                if(in==null)throw new IOException("File unavailable");
                byte[] bytes=readPack(in);DetectionPack candidate=DetectionPack.load(bytes,floor);
                runOnUiThread(()->{
                    setPackBusy(false);
                    if(isFinishing()||isDestroyed())return;
                    status.setText("Pack signature verified");
                    new AlertDialog.Builder(this).setTitle("Apply verified pack?")
                        .setMessage("Revision "+candidate.revision+" · "+candidate.entries.size()+" entries\nSource: "+candidate.source+"\n\nThis updates reference hashes only. Existing scan results keep their original revision until rescanned.")
                        .setPositiveButton("Apply",(d,w)->savePack(candidate,bytes)).setNegativeButton("Cancel",(d,w)->status.setText("Pack import cancelled")).show();
                });
            }catch(Exception e){runOnUiThread(()->{setPackBusy(false);status.setText("Pack rejected: "+Scanner.clean(e.getMessage(),160));});}
        });
    }
    private void savePack(DetectionPack candidate,byte[] bytes){
        if(running||packBusy)return;setPackBusy(true);
        worker.execute(()->{
            android.util.AtomicFile file=new android.util.AtomicFile(importedPackFile());
            FileOutputStream out=null;
            try{
                int floor=Math.max(activePack.revision+1,packPrefs().getInt("highest_revision",DetectionPack.BUILTIN_REVISION));
                DetectionPack fresh=DetectionPack.load(bytes,floor);if(fresh.revision!=candidate.revision)throw new IOException("Pack revision changed");
                out=file.startWrite();out.write(bytes);file.finishWrite(out);out=null;
                try(InputStream verify=file.openRead()){
                    byte[] saved=readPack(verify);if(!java.util.Arrays.equals(saved,bytes)||DetectionPack.load(saved,floor).revision!=fresh.revision)throw new IOException("Pack readback verification failed");
                }
                if(!packPrefs().edit().putInt("highest_revision",candidate.revision).commit())throw new IOException("Revision preference not saved");
                runOnUiThread(()->{activePack=fresh;packWarning="";refreshPackState();setPackBusy(false);status.setText("Detection pack updated. Rescan files to use it.");});
            }catch(Exception e){if(out!=null)file.failWrite(out);runOnUiThread(()->{setPackBusy(false);status.setText("Pack not saved: "+Scanner.clean(e.getMessage(),160));});}
        });
    }
    private void cleanupCache(){File[] fs=getCacheDir().listFiles();if(fs!=null)for(File f:fs)if(f.isFile()&&(f.getName().startsWith("mg-input-")||f.getName().startsWith("mg-nested-")))f.delete();}
    private LinearLayout vertical(){LinearLayout v=new LinearLayout(this);v.setOrientation(1);return v;}
    private LinearLayout row(){LinearLayout v=new LinearLayout(this);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private int dp(float d){return (int)(d*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable bg(int color,int radius){GradientDrawable b=new GradientDrawable();b.setColor(color);b.setCornerRadius(dp(radius));return b;}
    private TextView label(String t,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(t);v.setTextColor(color);v.setTextSize(size);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;}
    private void top(LinearLayout p,View v,int margin){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(margin);p.addView(v,lp);}
    private android.graphics.drawable.Drawable buttonBackground(int color,int radius){
        int ripple=color==ACCENT?0x24000000:0x24ffffff;
        android.graphics.drawable.RippleDrawable active=new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(ripple),bg(color,radius),null);
        android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled},bg(0xff292929,radius));
        states.addState(new int[]{},active);return states;
    }
    private Button button(String t,int col,int text){
        Button b=new Button(this);b.setText(t);b.setAllCaps(false);b.setTextSize(14);
        b.setTextColor(new android.content.res.ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{0xff858585,text}));
        b.setBackground(buttonBackground(col,8));b.setPadding(dp(12),0,dp(12),0);b.setMinHeight(dp(42));b.setMinWidth(0);return b;
    }
    private void chooseFiles(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);try{startActivityForResult(i,PICK);}catch(ActivityNotFoundException e){Toast.makeText(this,"No file picker available",Toast.LENGTH_LONG).show();}}
    private android.content.SharedPreferences folderPrefs(){return getSharedPreferences("selected_folders",MODE_PRIVATE);}
    private List<Uri> savedFolders(){
        Set<String> stored=new HashSet<>(folderPrefs().getStringSet("uris",Collections.emptySet()));
        Set<String> granted=new HashSet<>();
        for(UriPermission permission:getContentResolver().getPersistedUriPermissions())if(permission.isReadPermission())granted.add(permission.getUri().toString());
        if(stored.retainAll(granted))folderPrefs().edit().putStringSet("uris",stored).apply();
        List<Uri> out=new ArrayList<>();for(String raw:stored){Uri u=Uri.parse(raw);if(DocumentsContract.isTreeUri(u))out.add(u);}
        out.sort(Comparator.comparing(Uri::toString));return out;
    }
    private void updateFolderState(){
        if(folderState!=null)folderState.setText("Saved folders: "+savedFolders().size()+"  ·  Auto scan "+(folderPrefs().getBoolean("auto",false)?"on":"off"));
    }
    private void chooseFolder(boolean remember){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION|(remember?Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION:0));
        try{startActivityForResult(i,remember?ADD_TREE:TREE);}catch(ActivityNotFoundException e){Toast.makeText(this,"No file picker available",Toast.LENGTH_LONG).show();}
    }
    private void rememberFolder(Uri uri,int flags){
        if(!DocumentsContract.isTreeUri(uri)||savedFolders().size()>=MAX_FOLDERS|| (flags&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0){
            Toast.makeText(this,"Could not save folder access",Toast.LENGTH_LONG).show();return;
        }
        try{
            getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Set<String> existing=new HashSet<>();for(Uri u:savedFolders())existing.add(u.toString());existing.add(uri.toString());
            folderPrefs().edit().putStringSet("uris",existing).apply();updateFolderState();
            Toast.makeText(this,"Folder saved with read-only access",Toast.LENGTH_SHORT).show();
        }catch(SecurityException ex){Toast.makeText(this,"Provider does not allow persistent access; use a one-time scan",Toast.LENGTH_LONG).show();}
    }
    private void forgetFolder(Uri uri){
        Set<String> existing=new HashSet<>(folderPrefs().getStringSet("uris",Collections.emptySet()));existing.remove(uri.toString());
        folderPrefs().edit().putStringSet("uris",existing).apply();
        try{getContentResolver().releasePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(SecurityException ignored){}updateFolderState();
    }
    private void showFolders(){
        List<Uri> saved=savedFolders();
        LinearLayout content=vertical();content.setPadding(dp(16),dp(10),dp(16),dp(8));
        content.addView(label("Select the Minecraft game directory or instance folder, including mods, logs, config, crash-reports, launcher_log and any other relevant game-only folders. Access is read-only and revocable.",14,SUB,false));
        top(content,label("Folder blocked by Android?",16,TEXT,true),12);
        top(content,label("1. Using your launcher’s export feature or a file manager with authorized access, COPY the relevant game folders into a new folder in Documents, for example Documents/HamSZa-Review. Preserve the directory structure and originals.\n2. Return here and select that folder using Add or Scan once.\n3. For a thorough check, include mods, config, logs, crash-reports, launcher_log and other relevant game-only folders. If a folder limit is reached, scan subfolders separately. Do not copy accounts, passwords, session files, saves, screenshots or unrelated personal files.",13,SUB,false),6);
        CheckBox auto=new CheckBox(this);auto.setText("Scan saved folders on launch");auto.setChecked(folderPrefs().getBoolean("auto",false));
        auto.setOnCheckedChangeListener((b,on)->{folderPrefs().edit().putBoolean("auto",on).apply();updateFolderState();});top(content,auto,8);
        if(saved.isEmpty())top(content,label("No saved folders yet.",13,SUB,false),8);
        final AlertDialog[] holder={null};
        for(Uri u:saved){
            String name=Scanner.clean(DocumentsContract.getTreeDocumentId(u),150);
            LinearLayout row=row();TextView title=label(name,13,TEXT,false);row.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            Button remove=button("Remove",SURFACE,TEXT);row.addView(remove,new LinearLayout.LayoutParams(dp(96),dp(40)));
            remove.setOnClickListener(v->{forgetFolder(u);holder[0].dismiss();showFolders();});top(content,row,7);
        }
        top(content,label("Android 11+ may block Android/data. HamSZa cannot bypass this restriction. If you cannot copy the folder, use the launcher’s export feature or select accessible files individually.",12,SUB,false),10);
        ScrollView scroll=new ScrollView(this);scroll.addView(content);
        holder[0]=new AlertDialog.Builder(this).setTitle("Scan folders").setView(scroll)
          .setPositiveButton("Scan all",(d,w)->{if(!saved.isEmpty())startScanTrees(new ArrayList<>(),saved);})
          .setNeutralButton("Add",(d,w)->chooseFolder(true))
          .setNegativeButton("Scan once",(d,w)->chooseFolder(false)).create();
        holder[0].setOnShowListener(d->{holder[0].getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!saved.isEmpty());holder[0].getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(saved.size()<MAX_FOLDERS);});
        holder[0].show();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null){
            if(request==TREE||request==ADD_TREE)status.setText("No folder selected. If access is blocked, copy or export game folders to Documents/HamSZa-Review, then select that folder.");
            return;
        }
        if(request==REPORT){Uri uri=data.getData();String report=pendingReport;pendingReport=null;if(uri!=null&&report!=null)worker.execute(()->{try(OutputStream o=getContentResolver().openOutputStream(uri,"wt")){if(o==null)throw new IOException();o.write(report.getBytes(StandardCharsets.UTF_8));runOnUiThread(()->Toast.makeText(this,"Report saved",Toast.LENGTH_SHORT).show());}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Could not save report",Toast.LENGTH_LONG).show());}});return;}
        if(request==PACK&&data.getData()!=null){importPack(data.getData());return;}
        if(running||packBusy)return;List<Uri> uris=new ArrayList<>();
        if(request==PICK){selectionCapped=data.getClipData()!=null&&data.getClipData().getItemCount()>MAX_VISITED;if(data.getClipData()!=null){for(int j=0;j<data.getClipData().getItemCount()&&j<MAX_VISITED;j++){Uri u=data.getClipData().getItemAt(j).getUri();if(u!=null&&!uris.contains(u))uris.add(u);}}else if(data.getData()!=null)uris.add(data.getData());startScan(uris,null);}
        else if(request==TREE&&data.getData()!=null)startScan(uris,data.getData());
        else if(request==ADD_TREE&&data.getData()!=null){rememberFolder(data.getData(),data.getFlags());showFolders();}
    }
    private static final class ScanDirectory {
        final Uri tree;final String id,path;final int depth,priority;
        ScanDirectory(Uri tree,String id,String path,int depth,int priority){this.tree=tree;this.id=id;this.path=path;this.depth=depth;this.priority=priority;}
    }
    private String documentKey(Uri uri){
        try{return uri.getAuthority()+":"+DocumentsContract.getDocumentId(uri);}catch(Exception ex){return uri.toString();}
    }
    private void collect(ScanDirectory dir,Map<String,ScanOrder.Candidate<Uri>> out,Queue<ScanDirectory> pending,int[] visited,Set<String> seen,CoverageAudit audit) throws Exception{
        if(dir.depth>FolderPolicy.MAX_DEPTH){visited[1]=1;audit.skip(CoverageAudit.Reason.DEPTH_LIMIT,dir.path);return;}
        if(cancelled.get())return;
        if(!seen.add(dir.tree.getAuthority()+":"+dir.id)){audit.skip(CoverageAudit.Reason.DUPLICATE,dir.path);return;}
        Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(dir.tree,dir.id);
        String[] cols={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_LAST_MODIFIED};
        try(Cursor c=getContentResolver().query(children,cols,null,null,null)){
            if(c==null)throw new IOException("Folder unavailable");
            while(!cancelled.get()&&c.moveToNext()){
                if(visited[0]>=MAX_VISITED){visited[1]=1;audit.skip(CoverageAudit.Reason.VISIT_LIMIT,dir.path);break;}
                visited[0]++;audit.visited();
                String child=c.getString(0),name=c.getString(1),kind=c.getString(2),path=dir.path+"/"+name;
                if(child==null||name==null){audit.skip(CoverageAudit.Reason.FILE_UNAVAILABLE,path);continue;}
                if(DocumentsContract.Document.MIME_TYPE_DIR.equals(kind)){
                    if(dir.id.equals(child)){audit.skip(CoverageAudit.Reason.DUPLICATE,path);continue;}
                    if(FolderPolicy.privateDirectory(name)||FolderPolicy.privateDirectory(child)){audit.skip(CoverageAudit.Reason.PRIVATE_FOLDER,path);continue;}
                    pending.add(new ScanDirectory(dir.tree,child,path,dir.depth+1,ScanOrder.directoryPriority(name)));
                }else if(FolderPolicy.privateName(name)){audit.skip(CoverageAudit.Reason.PRIVATE_FILE,path);}
                else if(FolderPolicy.accepts(name,dir.path+"/"+dir.id)){
                    Uri childUri=DocumentsContract.buildDocumentUriUsingTree(dir.tree,child);
                    String key=documentKey(childUri);
                    if(!out.containsKey(key)){
                        long modified=c.getColumnCount()>3&&!c.isNull(3)?c.getLong(3):0;
                        out.put(key,new ScanOrder.Candidate<>(childUri,name,modified,false));audit.candidate();
                    }else audit.skip(CoverageAudit.Reason.DUPLICATE,path);
                }else audit.skip(CoverageAudit.Reason.UNSUPPORTED,path);
            }
        }
    }
    private String displayName(Uri u){try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())return Scanner.clean(c.getString(0),240);}catch(Exception ignored){}return "Selected file";}
    private long displaySize(Uri u){try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.SIZE},null,null,null)){if(c!=null&&c.moveToFirst()&&!c.isNull(0))return c.getLong(0);}catch(Exception ignored){}return -1;}
    private long freeCacheSpace(){try{return new android.os.StatFs(getCacheDir().getPath()).getAvailableBytes();}catch(RuntimeException e){return Long.MAX_VALUE;}}
    private boolean deviceBlocked(){
        try{
            if(android.os.Build.VERSION.SDK_INT>=30){
                PowerManager power=(PowerManager)getSystemService(POWER_SERVICE);
                if(power!=null&&power.getCurrentThermalStatus()>=PowerManager.THERMAL_STATUS_SEVERE)return true;
            }
            Intent battery=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if(battery!=null){
                int level=battery.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=battery.getIntExtra(BatteryManager.EXTRA_SCALE,-1),status=battery.getIntExtra(BatteryManager.EXTRA_STATUS,-1);
                boolean charging=status==BatteryManager.BATTERY_STATUS_CHARGING||status==BatteryManager.BATTERY_STATUS_FULL;
                if(!charging&&level>=0&&scale>0&&level*100L/scale<15)return true;
            }
        }catch(RuntimeException ignored){}
        return false;
    }
    private void startScan(List<Uri> selected,Uri tree){startScanTrees(selected,tree==null?Collections.emptyList():Collections.singletonList(tree));}
    private android.content.SharedPreferences snapshotPrefs(){return getSharedPreferences("folder_snapshots",MODE_PRIVATE);}
    private byte[] snapshotKey(){
        if(snapshotSecret!=null)return snapshotSecret;
        String old=snapshotPrefs().getString("secret","");
        if(!old.isEmpty()){
            try{byte[] k=android.util.Base64.decode(old,android.util.Base64.NO_WRAP);if(k.length==32){snapshotSecret=k;return k;}}catch(RuntimeException ignored){}
            throw new IllegalStateException("Local snapshot key unavailable");
        }
        byte[] k=new byte[32];new java.security.SecureRandom().nextBytes(k);
        if(!snapshotPrefs().edit().putString("secret",android.util.Base64.encodeToString(k,android.util.Base64.NO_WRAP)).commit())throw new IllegalStateException("Local snapshot key unavailable");
        snapshotSecret=k;return k;
    }
    private String snapshotFileKey(byte[] secret,Uri uri){
        String identifier=uri.toString();
        try{identifier=uri.getAuthority()+":"+DocumentsContract.getDocumentId(uri);}catch(Exception ignored){}
        return FolderSnapshot.opaqueKey(secret,"file:"+identifier);
    }
    private static final String BASELINE_PREFIX="scope_", RECENT_PREFIX="recent_";
    private FolderSnapshot loadSnapshot(String prefix,String scope){
        FolderSnapshot found=FolderSnapshot.parse(snapshotPrefs().getString(prefix+scope,null));
        return found!=null&&scope.equals(found.scopeKey)?found:null;
    }
    private String namesKey(String prefix,String scope){return (BASELINE_PREFIX.equals(prefix)?"names_":"recent_names_")+scope;}
    private String dateKey(String prefix,String scope){return (BASELINE_PREFIX.equals(prefix)?"date_":"recent_date_")+scope;}
    private Map<String,String> loadNames(String prefix,String scope){
        Map<String,String> names=new TreeMap<>();
        try{
            String raw=snapshotPrefs().getString(namesKey(prefix,scope),"{}");
            if(raw.length()>500000)return names;
            org.json.JSONObject json=new org.json.JSONObject(raw);Iterator<String> it=json.keys();
            while(it.hasNext()&&names.size()<FolderSnapshot.MAX_ENTRIES){
                String key=it.next();if(key.matches("[a-f0-9]{64}"))names.put(key,FolderSnapshot.safeDisplayName(json.optString(key)));
            }
        }catch(Exception ignored){}
        return names;
    }
    private boolean persistSnapshot(String prefix,FolderSnapshot snapshot,Map<String,String> names){
        if(!snapshot.fullyHashed())return false;
        SharedPreferences prefs=snapshotPrefs();String key=prefix+snapshot.scopeKey;int count=0;
        // Exact digest/opaque-scope records only; metadata keys do not consume scope slots.
        for(String k:prefs.getAll().keySet())if(k.startsWith(prefix)&&k.substring(prefix.length()).matches("[a-f0-9]{64}"))count++;
        if(count>=8&&!prefs.contains(key))return false;
        Map<String,String> safe=new TreeMap<>();
        for(Map.Entry<String,String> e:names.entrySet())if(e.getKey().matches("[a-f0-9]{64}")&&safe.size()<FolderSnapshot.MAX_ENTRIES)safe.put(e.getKey(),FolderSnapshot.safeDisplayName(e.getValue()));
        return prefs.edit().putString(key,snapshot.serialize()).putString(namesKey(prefix,snapshot.scopeKey),new org.json.JSONObject(safe).toString())
                .putLong(dateKey(prefix,snapshot.scopeKey),System.currentTimeMillis()).commit();
    }
    private String comparisonSection(String title,String prefix,FolderSnapshot previous,FolderSnapshot current){
        String text=title+"\n"+FolderSnapshot.compare(previous,current).report();
        if(previous!=null){
            text+="Reference coverage: "+previous.inventoryCoverage();
            long date=snapshotPrefs().getLong(dateKey(prefix,current.scopeKey),0);
            if(date>0)text+="Reference captured: "+new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.US).format(new Date(date))+"\n";
        }
        return text;
    }
    private void startScanTrees(List<Uri> selected,List<Uri> trees){
        if(running||packBusy)return;
        if(deviceBlocked()){status.setText("Scan not started: device is too hot or battery is below 15%.");return;}
        final DetectionPack scanPack=activePack;scannedPackVersion=packVersion();
        Set<String> directKeys=new HashSet<>();
        selected.removeIf(u->!directKeys.add(documentKey(u)));
        final CoverageAudit audit=new CoverageAudit(selected.size(),trees.size());
        final boolean selectedLimit=selectionCapped;selectionCapped=false;
        if(selectedLimit)audit.skip(CoverageAudit.Reason.SELECTION_LIMIT,"");
        running=true;showPage(0);cancelled.set(false);results.clear();resultFilter=0;filters.setSelection(0);list.removeAllViews();lastAudit=null;lastSnapshot=null;lastSnapshotNames=Collections.emptyMap();lastChangeDetails="";lastComparison="Scan in progress";refresh();
        progress.setVisibility(View.VISIBLE);pick.setEnabled(false);folder.setEnabled(false);packButton.setEnabled(false);export.setEnabled(false);reviewButton.setEnabled(false);coverageButton.setEnabled(false);historyButton.setEnabled(false);casesButton.setEnabled(false);cancel.setEnabled(true);status.setText("Preparing files…");
        worker.execute(()->{
            scanThread=Thread.currentThread();boolean capped=selectedLimit,enumerationIncomplete=selectedLimit;String error=null;
            FolderSnapshot.Builder inventory=null;Map<String,String> snapshotNames=new TreeMap<>();byte[] localKey=null;String history="Folder snapshots are available for folder scans only.";
            try{
                Map<String,ScanOrder.Candidate<Uri>> discovered=new LinkedHashMap<>();
                for(Uri u:selected)discovered.put(documentKey(u),new ScanOrder.Candidate<>(u,displayName(u),0,true));
                if(!trees.isEmpty()){
                    // Mixed direct selections are not the same folder scope; do not capture them as one.
                    if(!selected.isEmpty())history="Folder comparisons are available for folder-only selections.";
                    else try{
                        localKey=snapshotKey();List<String> treeKeys=new ArrayList<>();
                        for(Uri tree:trees)treeKeys.add(FolderSnapshot.opaqueKey(localKey,"tree:"+tree.toString()));
                        inventory=new FolderSnapshot.Builder(FolderSnapshot.scopeKey(treeKeys));
                    }catch(RuntimeException ex){history="Local snapshot storage unavailable.";}
                    int[] visits={0,0};int inaccessible=0;
                    Queue<ScanDirectory> pending=new PriorityQueue<>(Comparator.comparingInt((ScanDirectory d)->d.depth==0?-1:d.priority).thenComparingInt(d->d.depth).thenComparing(d->d.path));
                    Set<String> seen=new HashSet<>();
                    for(Uri tree:trees){
                        if(cancelled.get())break;
                        try{
                            String id=DocumentsContract.getTreeDocumentId(tree),name=displayName(DocumentsContract.buildDocumentUriUsingTree(tree,id));
                            if(FolderPolicy.privateDirectory(name)||FolderPolicy.privateDirectory(id)){audit.skip(CoverageAudit.Reason.PRIVATE_FOLDER,name);enumerationIncomplete=true;}
                            else pending.add(new ScanDirectory(tree,id,name,0,-1));
                        }catch(Exception ex){inaccessible++;audit.skip(CoverageAudit.Reason.FOLDER_UNAVAILABLE,"");}
                    }
                    while(!pending.isEmpty()&&!cancelled.get()){
                        if(visits[0]>=MAX_VISITED){audit.skip(CoverageAudit.Reason.VISIT_LIMIT,"");visits[1]=1;break;}
                        ScanDirectory dir=pending.remove();
                        try{collect(dir,discovered,pending,visits,seen,audit);}
                        catch(Exception ex){if(cancelled.get())break;inaccessible++;audit.skip(CoverageAudit.Reason.FOLDER_UNAVAILABLE,dir.path);}
                    }
                    capped|=visits[1]!=0;enumerationIncomplete|=capped||inaccessible>0;
                    if(inaccessible>0)error="Some selected folders were unavailable. Copy/export blocked game folders to Documents/HamSZa-Review and select them.";
                }
                List<ScanOrder.Candidate<Uri>> ordered=ScanOrder.ordered(discovered.values());
                selected.clear();
                // Inventory enumerated names even if the inspection budget excludes their content.
                // A missing digest is unknown; it is not a missing file.
                if(inventory!=null)for(ScanOrder.Candidate<Uri> item:ordered)try{
                    if(!FolderPolicy.privateName(item.name)){
                        String fk=snapshotFileKey(localKey,item.item);inventory.record(fk,null);
                        if(snapshotNames.size()<FolderSnapshot.MAX_ENTRIES)snapshotNames.put(fk,FolderSnapshot.safeDisplayName(item.name));
                    }
                }catch(RuntimeException ex){enumerationIncomplete=true;}
                for(int i=0;i<ordered.size();i++){
                    if(i>=MAX_FILES){capped=true;audit.skip(CoverageAudit.Reason.FILE_LIMIT,ordered.get(i).name);continue;}
                    selected.add(ordered.get(i).item);
                }
                for(int i=0;i<selected.size()&&!cancelled.get();i++){
                    Uri u=selected.get(i);String name=discovered.get(documentKey(u)).name;final int index=i+1,total=selected.size();
                    runOnUiThread(()->status.setText(index+" / "+total+"  ·  "+name));
                    if(!FolderPolicy.privateName(name)&&deviceBlocked()){error="Scan stopped: device is too hot or battery is below 15%.";cancelled.set(true);break;}
                    Scanner.Result r;
                    long fileSize=FolderPolicy.privateName(name)?-1:displaySize(u);
                    if(FolderPolicy.privateName(name)){
                        r=new Scanner.Result(name);r.packVersion=scannedPackVersion;r.format="SKIPPED";r.warn("Potential account or credential file: not inspected.");audit.skip(CoverageAudit.Reason.PRIVATE_FILE,name);
                    }else if(fileSize>Scanner.FILE_LIMIT){
                        r=new Scanner.Result(name);r.packVersion=scannedPackVersion;r.warn("File exceeds the 64 MiB limit");audit.skip(CoverageAudit.Reason.FILE_LIMIT,name);
                    }else if(fileSize>0&&freeCacheSpace()<fileSize*2){
                        r=new Scanner.Result(name);r.packVersion=scannedPackVersion;r.incomplete=true;r.warn("Not enough free space for the temporary copy");audit.skip(CoverageAudit.Reason.OTHER_ERROR,name);
                    }else try(InputStream in=getContentResolver().openInputStream(u)){
                        if(in==null)throw new IOException("File unavailable");
                        String key=keyFor(u);r=new Scanner(scanPack).scan(in,name,getCacheDir(),readBaseline(key));r.sourceKey=key;
                    }catch(InterruptedIOException ignored){cancelled.set(true);break;}catch(Exception e){r=new Scanner.Result(name);r.packVersion=scannedPackVersion;r.invalid=true;r.warn("Could not read selected file.");audit.skip(CoverageAudit.Reason.FILE_UNAVAILABLE,name);}
                    if(!FolderPolicy.privateName(name))audit.fileFinished(r.invalid,r.incomplete,name);
                    if(inventory!=null&&!FolderPolicy.privateName(name))try{String fk=snapshotFileKey(localKey,u);inventory.record(fk,r.sha256);}catch(RuntimeException ex){enumerationIncomplete=true;}
                    final Scanner.Result result=r;runOnUiThread(()->{results.add(result);if(results.size()==1)list.removeAllViews();if(results.size()%10==0||results.size()==1)refresh();});
                }
            }catch(Exception e){error="Scan could not finish. Check access and try again.";enumerationIncomplete=true;audit.skip(CoverageAudit.Reason.OTHER_ERROR,"");}
            finally{
                scanThread=null;Thread.interrupted();boolean stopped=cancelled.get();boolean limit=capped;String failure=error;
                FolderSnapshot snapshot=null;String details="";
                if(inventory!=null)try{
                    snapshot=inventory.build(!stopped&&!enumerationIncomplete&&failure==null);
                    FolderSnapshot baseline=loadSnapshot(BASELINE_PREFIX,snapshot.scopeKey);
                    FolderSnapshot previous=loadSnapshot(RECENT_PREFIX,snapshot.scopeKey);
                    history=snapshot.inventoryCoverage()+"\n"+comparisonSection("PREVIOUS FULLY HASHED SCAN",RECENT_PREFIX,previous,snapshot)
                            +"\n"+comparisonSection("SAVED BASELINE",BASELINE_PREFIX,baseline,snapshot);
                    if(previous!=null)details="PREVIOUS SCAN (local names)\n"+FolderSnapshot.localChangeDetails(previous,snapshot,loadNames(RECENT_PREFIX,snapshot.scopeKey),snapshotNames);
                    if(baseline!=null)details+=(details.isEmpty()?"":"\n")+"SAVED BASELINE (local names)\n"+FolderSnapshot.localChangeDetails(baseline,snapshot,loadNames(BASELINE_PREFIX,snapshot.scopeKey),snapshotNames);
                    if(snapshot.fullyHashed()){
                        if(!persistSnapshot(RECENT_PREFIX,snapshot,snapshotNames))history+="\nCould not retain this inventory for the next comparison. Existing references were not replaced.\n";
                        else history+="\nThis fully hashed inventory is retained for the next comparison. Saved baseline unchanged.\n";
                    }else history+="\nIncomplete enumeration or digests: previous fully hashed inventory and saved baseline preserved.\n";
                }catch(RuntimeException e){history="Local snapshot comparison unavailable.";}
                final FolderSnapshot finalSnapshot=snapshot;final String finalHistory=history,finalDetails=details;final CoverageAudit finished=audit.finish(stopped);
                runOnUiThread(()->{lastAudit=finished;lastSnapshot=finalSnapshot;lastSnapshotNames=new TreeMap<>(snapshotNames);lastComparison=finalHistory;lastChangeDetails=finalDetails;running=false;progress.setVisibility(View.GONE);pick.setEnabled(true);folder.setEnabled(true);packButton.setEnabled(true);cancel.setEnabled(false);coverageButton.setEnabled(true);historyButton.setEnabled(true);casesButton.setEnabled(true);export.setEnabled(true);reviewButton.setEnabled(true);status.setText(failure!=null?"Error: "+failure:stopped?"Scan stopped":limit?"Scan finished (limit or access issue). See Coverage.":results.isEmpty()?"No supported files found":finished.incomplete()?"Scan finished with coverage gaps. See Coverage.":"Scan complete");refresh();renderResults();showPage(1);});
            }
        });
    }
    private void refresh(){
        int[] n=ResultPresentation.totals(results);
        String s=results.isEmpty()?"No files inspected":"Inspected "+results.size()+" files\n"+n[0]+" artifact matches  ·  "+n[1]+" family indicators\n"+n[2]+" files need review  ·  "+n[3]+" no indicators\n"+n[4]+" incomplete / unreadable (may overlap)";
        summary.setText(s);reviewSummary.setText(s);if(familySummary!=null)familySummary.setText(running?"Collecting evidence; overview available after the scan.":results.isEmpty()?"Run a scan to compare selected archives, logs and configs.":EvidenceCorrelation.overview(results));
        if(logGroupSummary!=null)logGroupSummary.setText(running?"Grouping observations after scan…":LogFindingGroups.overview(results));
        if(openReview!=null)openReview.setEnabled(!running&&lastAudit!=null);
    }
    private void renderResults(){
        if(list==null)return;list.removeAllViews();
        for(Scanner.Result r:ResultPresentation.prioritized(results))if(visibleResult(r))addResult(r);
        if(list.getChildCount()==0)top(list,label(results.isEmpty()?"Results appear here after scanning.":"No files in this filter.",14,SUB,false),12);
    }
    private boolean visibleResult(Scanner.Result r){
        if(resultFilter==5)return ResultPresentation.isLog(r);
        if(resultFilter==6)return !ResultPresentation.isLog(r)&&ResultPresentation.visible(r,2);
        return ResultPresentation.visible(r,resultFilter);
    }
    private void addResult(Scanner.Result r){
        if(!visibleResult(r))return;
        LinearLayout panel=vertical();panel.setPadding(dp(12),dp(10),dp(12),dp(10));panel.setBackground(buttonBackground(SURFACE,8));panel.setClickable(true);panel.setFocusable(true);
        ResultPresentation.Level level=ResultPresentation.level(r);
        int color=level==ResultPresentation.Level.REFERENCE?RED:level==ResultPresentation.Level.FAMILY||level==ResultPresentation.Level.REVIEW||level==ResultPresentation.Level.PARTIAL||level==ResultPresentation.Level.UNREADABLE?AMBER:SUB;
        panel.addView(label(r.name,15,TEXT,true));
        top(panel,label(ResultPresentation.confidenceLabel(r),12,color,true),4);
        top(panel,label("Coverage: "+ResultPresentation.coverageLabel(r),12,SUB,false),3);
        top(panel,label(ResultPresentation.confidenceExplanation(ResultPresentation.confidence(r)),12,SUB,false),4);
        top(panel,label((r.format.contains("LOG")?r.logLines+" lines":r.format.contains("CONFIG")?"Config":r.classes+" classes")+"  ·  "+r.findings.size()+" findings  ›",12,SUB,false),5);
        top(list,panel,7);panel.setOnClickListener(v->detail(r));
    }
    private String keyFor(Uri uri){
        try{return Scanner.hex(java.security.MessageDigest.getInstance("SHA-256").digest(uri.toString().getBytes(StandardCharsets.UTF_8)));}catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    private Scanner.Baseline readBaseline(String key){
        String raw=getSharedPreferences("baselines",MODE_PRIVATE).getString(key,null);if(raw==null)return null;
        try{String[] a=raw.split(":");long size=Long.parseLong(a[0]);if(size>=0&&size<=Scanner.FILE_LIMIT&&a[1].matches("[a-f0-9]{64}"))return new Scanner.Baseline(size,a[1]);}catch(RuntimeException ignored){}
        return null;
    }
    private void saveBaseline(Scanner.Result r){
        if(r.sourceKey.isEmpty()||r.sha256.isEmpty())return;
        SharedPreferences store=getSharedPreferences("baselines",MODE_PRIVATE);if(!store.contains(r.sourceKey)&&store.getAll().size()>=1024){Toast.makeText(this,"Baseline limit reached. Remove an existing baseline first.",Toast.LENGTH_LONG).show();return;}
        store.edit().putString(r.sourceKey,r.bytes+":"+r.sha256).apply();
        Toast.makeText(this,"Baseline saved. Select the same file again to compare.",Toast.LENGTH_LONG).show();
    }
    private void detail(Scanner.Result r){
        ScrollView scroll=new ScrollView(this);LinearLayout content=vertical();content.setPadding(dp(15),dp(8),dp(15),dp(12));
        if(!r.sourceKey.isEmpty()&&!r.sha256.isEmpty()){
            TextView desc=label("Baseline: "+(readBaseline(r.sourceKey)!=null?"saved":"not saved"),13,SUB,false);content.addView(desc);
            LinearLayout actions=row();Button save=button("Save baseline",SURFACE,TEXT);Button reset=button("Remove",SURFACE,TEXT);
            actions.addView(save,new LinearLayout.LayoutParams(0,dp(42),1));actions.addView(reset,new LinearLayout.LayoutParams(0,dp(42),.55f));
            save.setOnClickListener(v->{new AlertDialog.Builder(this).setTitle("Save this file as the baseline?").setMessage("Only the file size and SHA-256 are stored, not its contents. A baseline does not certify the file as safe.").setPositiveButton("Save",(d,w)->{saveBaseline(r);desc.setText("Baseline: "+(readBaseline(r.sourceKey)!=null?"saved":"not saved"));}).setNegativeButton("Cancel",null).show();});
            reset.setOnClickListener(v->{getSharedPreferences("baselines",MODE_PRIVATE).edit().remove(r.sourceKey).apply();desc.setText("Baseline: not saved");});
            top(content,actions,5);
        }
        String detailReport=EvidenceReport.text(Collections.singletonList(r),r.packVersion);TextView t=label(detailReport,14,TEXT,false);t.setTextIsSelectable(true);top(content,t,12);scroll.addView(content);
        new AlertDialog.Builder(this).setTitle(ResultPresentation.label(ResultPresentation.level(r))).setView(scroll).setPositiveButton("Close",null).setNeutralButton("Copy",(d,w)->{ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText(Brand.NAME,detailReport));Toast.makeText(this,"Copied",Toast.LENGTH_SHORT).show();}).show();
    }
    private String batchText(){return EvidenceReport.text(new ArrayList<>(results),scannedPackVersion,lastAudit,lastComparison);}
    private String batchJson(){return EvidenceReport.json(new ArrayList<>(results),scannedPackVersion,lastAudit,lastComparison);}
    private void reviewBatch(){
        if(lastAudit==null||running)return;
        final String report=batchText();
        ScrollView scroll=new ScrollView(this);TextView text=label(previewText(report),13,TEXT,false);text.setTextIsSelectable(true);text.setPadding(dp(16),dp(10),dp(16),dp(10));scroll.addView(text);
        new AlertDialog.Builder(this).setTitle("Moderator evidence review").setView(scroll).setPositiveButton("Close",null).setNeutralButton("Copy",(d,w)->{
            ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText(Brand.NAME+" review",report));Toast.makeText(this,"Copied",Toast.LENGTH_SHORT).show();
        }).show();
    }
    private void export(){
        if(lastAudit==null||running)return;
        new AlertDialog.Builder(this).setTitle("Export evidence").setItems(new String[]{"Text report (.txt)","Structured report (.json)"},(d,w)->exportFormat(w==1)).setNegativeButton("Cancel",null).show();
    }
    private void exportFormat(boolean json){
        pendingReport=json?batchJson():batchText();
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType(json?"application/json":"text/plain");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,json?"HamSZa-evidence.json":"HamSZa-evidence.txt");
        try{startActivityForResult(i,REPORT);}catch(ActivityNotFoundException e){pendingReport=null;Toast.makeText(this,"No file picker available",Toast.LENGTH_LONG).show();}
    }
    private static String previewText(String text){return text.length()>80000?text.substring(0,80000)+"\n\nPreview limit reached. Export the available bounded report or scan smaller batches.":text;}
    private ScrollView scrollText(String text){
        ScrollView scroll=new ScrollView(this);TextView t=label(previewText(text),13,TEXT,false);t.setTextIsSelectable(true);t.setPadding(dp(16),dp(10),dp(16),dp(10));scroll.addView(t);return scroll;
    }
    private void showCoverage(){
        if(lastAudit==null||running)return;
        new AlertDialog.Builder(this).setTitle("Scan coverage").setView(scrollText(lastAudit.text())).setPositiveButton("Close",null).show();
    }
    private void showHistory(){
        if(running||packBusy)return;
        final FolderSnapshot current=lastSnapshot;
        AlertDialog.Builder dlg=new AlertDialog.Builder(this).setTitle("Folder history").setView(scrollText(lastComparison
                +(lastChangeDetails.isEmpty()?"":"\nLOCAL FILE CHANGES (not exported)\n"+lastChangeDetails)
                +"\nThe previous fully hashed inventory is retained automatically after a folder-only scan. A saved baseline is separate and changes only when you confirm. "
                +"Partial enumeration or unreadable files cannot replace either reference. SHA-256 comparison is separate from content analysis and never proves a player clean. "
                +"Up to eight scopes per reference type. Local display names and opaque IDs are excluded from exported comparison summaries."));
        if(current!=null&&current.fullyHashed())dlg.setPositiveButton("Save baseline",(d,w)->{
            new AlertDialog.Builder(this).setTitle("Save current folder baseline?").setMessage("This replaces the manually saved baseline for exactly this folder selection. The automatic previous-inventory reference is separate. Missing or changed files are not proof of cheating.").setPositiveButton("Save",(q,z)->{
                try{
                    if(!persistSnapshot(BASELINE_PREFIX,current,lastSnapshotNames))throw new IOException("Save failed or scope limit reached");
                    status.setText("Folder baseline saved. Scan the same folders again to compare.");
                }catch(Exception ex){status.setText("Could not save folder baseline. Check the eight-scope limit.");}
            }).setNegativeButton("Cancel",null).show();
        });
        dlg.setNeutralButton("Clear history",(d,w)->new AlertDialog.Builder(this).setTitle("Remove all folder comparisons?").setMessage("This removes saved baselines and previous-scan inventories only, not any game files or moderator cases.").setPositiveButton("Remove",(q,z)->{
            SharedPreferences.Editor edit=snapshotPrefs().edit();
            for(String k:snapshotPrefs().getAll().keySet())if(k.startsWith("scope_")||k.startsWith("names_")||k.startsWith("date_")||k.startsWith("recent_"))edit.remove(k);
            if(edit.commit()){lastComparison="Folder history cleared. Scan the same folders to compare again.";lastChangeDetails="";status.setText("Folder history removed.");}
            else status.setText("Could not remove folder history.");
        }).setNegativeButton("Cancel",null).show());
        dlg.setNegativeButton("Close",null).show();
    }
    private CaseStore cases(){return new CaseStore(new File(getFilesDir(),"moderator-cases"));}
    private String caseTitle(CaseStore.Entry e){
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.US).format(new Date(e.created))+" · "+e.id.substring(e.id.length()-8);
    }
    private void showCases(){
        if(running||packBusy)return;
        try{
            List<CaseStore.Entry> records=cases().list();String[] labels=new String[records.size()];for(int i=0;i<labels.length;i++)labels[i]=caseTitle(records.get(i));
            AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle("Local moderator cases");
            if(records.isEmpty())dialog.setMessage("No saved cases. Save a reviewed scan using the consent checklist. Cases remain in app-private storage unless exported.");
            else dialog.setItems(labels,(d,w)->showCase(records.get(w)));
            if(lastAudit!=null)dialog.setPositiveButton("Save current",(d,w)->saveCaseChecklist());
            dialog.setNegativeButton("Close",null).show();
        }catch(IOException ex){status.setText("Could not read local cases.");}
    }
    private void saveCaseChecklist(){
        final boolean[] steps=new boolean[CaseStore.STEPS.length];
        final String report=batchText();
        if(report.getBytes(StandardCharsets.UTF_8).length>CaseStore.MAX_BYTES-4096){status.setText("Report too large for one local case; review smaller folder scans.");return;}
        new AlertDialog.Builder(this).setTitle("Moderator checklist").setMultiChoiceItems(CaseStore.STEPS,steps,(d,w,on)->steps[w]=on)
            .setPositiveButton("Review and save",(d,w)->{
                if(!steps[0]){Toast.makeText(this,"Confirm consent and scope before saving",Toast.LENGTH_LONG).show();return;}
                new AlertDialog.Builder(this).setTitle("Review case contents").setView(scrollText(CaseStore.checklist(steps)+"\n"+report)).setPositiveButton("Save privately",(q,z)->{
                    try{CaseStore.Entry entry=cases().save(steps,report);status.setText("Local moderator case saved");showCase(entry);}
                    catch(IOException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}
                }).setNegativeButton("Cancel",null).show();
            }).setNegativeButton("Cancel",null).show();
    }
    private void showCase(CaseStore.Entry entry){
        try{
            String report=cases().read(entry.id);
            new AlertDialog.Builder(this).setTitle("Case "+caseTitle(entry)).setView(scrollText(report)).setPositiveButton("Close",null)
                .setNeutralButton("Export TXT",(d,w)->{pendingReport=report;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("text/plain");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"HamSZa-case-"+entry.id.substring(entry.id.length()-8)+".txt");try{startActivityForResult(i,REPORT);}catch(ActivityNotFoundException ex){pendingReport=null;status.setText("No file picker available.");}})
                .setNegativeButton("Delete",(d,w)->new AlertDialog.Builder(this).setTitle("Delete this local case?").setMessage("The saved report will be removed. Game files are not affected.").setPositiveButton("Delete",(q,z)->{try{if(cases().delete(entry.id))showCases();else status.setText("Could not delete case.");}catch(IOException ex){status.setText("Could not delete case.");}}).setNegativeButton("Cancel",null).show()).show();
        }catch(IOException ex){status.setText("Could not read case.");}
    }
    @Override protected void onStop(){
        super.onStop();
        // Never keep a scan running intentionally behind a closed/hidden UI.
        if(running){cancelled.set(true);Thread t=scanThread;if(t!=null)t.interrupt();}
    }
    @Override protected void onDestroy(){cancelled.set(true);Thread t=scanThread;if(t!=null)t.interrupt();worker.shutdownNow();cleanupCache();super.onDestroy();}
}
