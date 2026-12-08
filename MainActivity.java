package com.vcp.videocutterpremium;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.arthenica.ffmpegkit.FFmpegKit;
import com.arthenica.ffmpegkit.FFmpegSession;
import com.arthenica.ffmpegkit.ReturnCode;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private static final int PICK_VIDEO = 1101;
    private static final int PICK_MERGE = 1102;
    private static final int GOLD = Color.rgb(239, 198, 61);
    private static final int BG = Color.rgb(36, 36, 47);
    private static final int PANEL = Color.rgb(48, 48, 60);
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private Uri selectedVideo;
    private final ArrayList<Uri> mergeUris = new ArrayList<>();
    private String selectedOperation = "trim";
    private TextView status;
    private ProgressBar progress;
    private Button pickButton;
    private Button runButton;
    private boolean running = false;
    private File secondaryOutput = null;

    private static class Tool {
        final String id, title, hint;
        Tool(String id, String title, String hint) { this.id=id; this.title=title; this.hint=hint; }
    }

    private final List<Tool> tools = Arrays.asList(
        new Tool("trim", "قص الفيديو", "قص سريع دون إعادة ترميز"),
        new Tool("split", "تقسيم الفيديو", "إنشاء مقطعين من فيديو واحد"),
        new Tool("merge", "دمج المقاطع", "دمج مقاطع متوافقة دون إعادة ترميز"),
        new Tool("mute", "كتم الصوت", "إزالة المسار الصوتي مع نسخ الفيديو"),
        new Tool("audio", "استخراج الصوت AAC", "حفظ مسار AAC بصيغة M4A دون إعادة ترميز")
    );

    @Override public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(Color.rgb(30,30,39));
        getWindow().getDecorView().setSystemUiVisibility(0);
        buildHome();
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setGravity(Gravity.RIGHT); t.setTextDirection(View.TEXT_DIRECTION_RTL); return t;
    }
    private LinearLayout column() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private void pad(View v, int all) { v.setPadding(dp(all),dp(all),dp(all),dp(all)); }
    private TextView card(String title, String subtitle) {
        TextView t=text(title+"\n"+subtitle,15,Color.WHITE,true); t.setBackgroundColor(PANEL); pad(t,14);
        t.setGravity(Gravity.CENTER_VERTICAL|Gravity.RIGHT); t.setMinHeight(dp(82)); return t;
    }
    private Button button(String label, boolean primary) {
        Button b=new Button(this); b.setText(label); b.setTextColor(primary?BG:GOLD); b.setAllCaps(false);
        b.setTextSize(14); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(primary?GOLD:Color.rgb(65,64,77)));
        return b;
    }

    private void buildHome() {
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(BG);
        LinearLayout root=column(); root.setPadding(dp(18),dp(18),dp(18),dp(24)); scroll.addView(root);
        TextView brand=text("VCP",34,GOLD,true); brand.setGravity(Gravity.RIGHT); root.addView(brand);
        root.addView(text("Video Cutter Premium",20,Color.WHITE,true));
        TextView tagline=text("محرر فيديو مستقل — معالجة محلية على الهاتف",12,Color.LTGRAY,false); tagline.setPadding(0,dp(4),0,dp(18)); root.addView(tagline);
        LinearLayout privacy=column(); privacy.setBackgroundColor(Color.rgb(32,58,50)); pad(privacy,12);
        privacy.addView(text("خصوصيتك أولاً",14,Color.rgb(128,224,176),true));
        privacy.addView(text("تتم معالجة الملفات داخل الهاتف. لا نرفع الفيديوهات إلى خوادم التطبيق.",11,Color.WHITE,false));
        root.addView(privacy);
        root.addView(text("أدوات التحرير",19,Color.WHITE,true)).setPadding(0,dp(20),0,dp(10));
        for (Tool tool:tools) {
            TextView item=card(tool.title,tool.hint); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=dp(9); root.addView(item,lp);
            item.setOnClickListener(v -> chooseTool(tool));
        }
        root.addView(text("VCP 0.2.0 • FFmpeg Native Engine",10,Color.GRAY,false));
        setContentView(scroll);
    }

    private void chooseTool(Tool tool) {
        if (running) return;
        selectedOperation=tool.id;
        if ("merge".equals(tool.id)) { pickMerge(); return; }
        pickVideo();
    }

    private void pickVideo() {
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("video/*"); i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i,PICK_VIDEO);
    }
    private void pickMerge() {
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("video/*"); i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true); i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i,PICK_MERGE);
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,@Nullable Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if (resultCode!=Activity.RESULT_OK || data==null) return;
        if (requestCode==PICK_VIDEO && data.getData()!=null) { selectedVideo=data.getData(); showOptions(); }
        if (requestCode==PICK_MERGE) {
            mergeUris.clear();
            if (data.getClipData()!=null) { for(int i=0;i<data.getClipData().getItemCount();i++) mergeUris.add(data.getClipData().getItemAt(i).getUri()); }
            else if(data.getData()!=null) mergeUris.add(data.getData());
            if (mergeUris.size()<2) { toast("اختر مقطعين على الأقل للدمج"); return; }
            showOptions();
        }
    }

    private void showOptions() {
        Tool tool=null; for(Tool t:tools) if(t.id.equals(selectedOperation)) tool=t;
        LinearLayout layout=column(); layout.setPadding(dp(18),dp(8),dp(18),dp(4));
        ArrayList<EditText> inputs=new ArrayList<>();
        String[] labels;
        switch(selectedOperation) {
            case "trim": labels=new String[]{"البداية بالثواني","النهاية بالثواني"}; break;
            case "split": labels=new String[]{"نقطة التقسيم بالثواني"}; break;
            default: labels=new String[]{};
        }
        String[] defaults;
        switch(selectedOperation) {
            case "trim": defaults=new String[]{"0","10"}; break;
            case "split": defaults=new String[]{"5"}; break;
            default: defaults=new String[]{};
        }
        for(int n=0;n<labels.length;n++) {
            TextView label=text(labels[n],12,Color.LTGRAY,false); layout.addView(label);
            EditText e=new EditText(this); e.setSingleLine(true); e.setText(defaults[n]); e.setTextColor(Color.WHITE); e.setHintTextColor(Color.GRAY);
            e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GOLD)); e.setInputType(labels[n].contains("النسبة")?android.text.InputType.TYPE_CLASS_TEXT:android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL|android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
            layout.addView(e); inputs.add(e);
        }
        String title=tool==null?"إعدادات العملية":tool.title;
        new AlertDialog.Builder(this).setTitle(title).setView(layout)
            .setNegativeButton("إلغاء",(d,w)->{})
            .setPositiveButton("بدء المعالجة",(d,w)->startProcessing(inputs)).show();
    }

    private String val(List<EditText> es,int index,String fallback) { return index<es.size()?es.get(index).getText().toString().trim():fallback; }
    private void startProcessing(List<EditText> inputs) {
        if(running) return;
        running=true; secondaryOutput=null; showProgressScreen();
        worker.execute(() -> {
            try {
                File output=new File(getCacheDir(),"vcp_"+System.currentTimeMillis()+extensionFor(selectedOperation));
                String[] args=buildCommand(inputs,output);
                FFmpegKit.executeWithArgumentsAsync(args, session -> {
                    main.post(() -> {
                        running=false;
                        if(ReturnCode.isSuccess(session.getReturnCode()) && output.exists() && output.length()>0) {
                            Uri saved=saveOutput(output,output.getName());
                            Uri savedSecond=null;
                            if (secondaryOutput!=null && secondaryOutput.exists()) savedSecond=saveOutput(secondaryOutput,secondaryOutput.getName());
                            status.setText(saved==null?"اكتملت المعالجة، لكن تعذر حفظ الملف في المعرض.":(savedSecond!=null?"تم إنشاء الجزأين وحفظهما في مجلد Movies/VCP.":"اكتملت المعالجة بنجاح.\nتم الحفظ في مجلد Movies/VCP."));
                            runButton.setEnabled(true); runButton.setText("فتح الملف الناتج"); runButton.setOnClickListener(v -> { if(saved!=null) openOutput(saved,"audio".equals(selectedOperation)); });
                        } else {
                            String detail=session.getFailStackTrace();
                            status.setText("فشلت العملية. قد لا يدعم إصدار المحرك الترميز المطلوب أو قد تكون إعدادات الملف غير مناسبة.\n"+(detail==null?"":detail));
                            runButton.setEnabled(true); runButton.setText("العودة للرئيسية"); runButton.setOnClickListener(v->buildHome());
                        }
                        progress.setVisibility(View.GONE);
                    });
                });
            } catch(Exception ex) {
                main.post(() -> { running=false; progress.setVisibility(View.GONE); status.setText("خطأ: "+ex.getMessage()); runButton.setEnabled(true); runButton.setText("العودة للرئيسية"); runButton.setOnClickListener(v->buildHome()); });
            }
        });
    }

    private String extensionFor(String op) { return "audio".equals(op)?".m4a":".mp4"; }

    private String[] buildCommand(List<EditText> es,File output) throws Exception {
        ArrayList<String> a=new ArrayList<>(); a.add("-y");
        if("merge".equals(selectedOperation)) {
            File list=new File(getCacheDir(),"vcp_concat_"+System.currentTimeMillis()+".txt");
            StringBuilder body=new StringBuilder(); int i=0;
            for(Uri uri:mergeUris) { File f=copyUri(uri,"merge_"+(i++)+".mp4"); body.append("file '").append(f.getAbsolutePath().replace("'","'\\''")).append("'\n"); }
            try(FileOutputStream fos=new FileOutputStream(list)){fos.write(body.toString().getBytes("UTF-8"));}
            a.addAll(Arrays.asList("-f","concat","-safe","0","-i",list.getAbsolutePath(),"-c","copy",output.getAbsolutePath())); return a.toArray(new String[0]);
        }
        if(selectedVideo==null) throw new Exception("لم يتم اختيار فيديو.");
        File input=copyUri(selectedVideo,"vcp_input_"+System.currentTimeMillis()+".mp4");
        String p=input.getAbsolutePath(),o=output.getAbsolutePath();
        switch(selectedOperation) {
            case "trim": { double s=number(val(es,0,"0"),0),e=number(val(es,1,"10"),10); if(e<=s) throw new Exception("وقت النهاية يجب أن يكون أكبر من البداية."); a.addAll(Arrays.asList("-ss",String.valueOf(s),"-i",p,"-t",String.valueOf(e-s),"-c","copy",o)); break; }
            case "split": { double t=number(val(es,0,"5"),5); File second=new File(output.getParent(),"vcp_part2_"+System.currentTimeMillis()+".mp4");
                FFmpegSession firstSession=FFmpegKit.executeWithArguments(new String[]{"-y","-i",p,"-t",String.valueOf(t),"-c","copy",output.getAbsolutePath()});
                if (!ReturnCode.isSuccess(firstSession.getReturnCode())) throw new Exception("تعذر إنشاء الجزء الأول.");
                secondaryOutput=second;
                a.addAll(Arrays.asList("-ss",String.valueOf(t),"-i",p,"-c","copy",second.getAbsolutePath())); break; }
            case "mute": a.addAll(Arrays.asList("-i",p,"-an","-c:v","copy",o)); break;
            case "audio": a.addAll(Arrays.asList("-i",p,"-vn","-c:a","copy","-movflags","+faststart",o)); break;
            default: throw new Exception("هذه الأداة لم تجهز بعد.");
        }
        return a.toArray(new String[0]);
    }

    private double number(String s,double fallback) { try{return Double.parseDouble(s);}catch(Exception e){return fallback;} }

    private File copyUri(Uri uri,String name) throws Exception {
        File target=new File(getCacheDir(),name);
        try(InputStream in=getContentResolver().openInputStream(uri); OutputStream out=new FileOutputStream(target)) {
            if(in==null) throw new Exception("تعذر فتح الملف المحدد."); byte[] buffer=new byte[1024*1024]; int n;
            while((n=in.read(buffer))>0) out.write(buffer,0,n);
        }
        return target;
    }

    private Uri saveOutput(File file,String displayName) {
        try {
            if(Build.VERSION.SDK_INT>=29) {
                ContentValues values=new ContentValues(); values.put(MediaStore.MediaColumns.DISPLAY_NAME,displayName);
                values.put(MediaStore.MediaColumns.MIME_TYPE,mimeFor(displayName));
                values.put(MediaStore.MediaColumns.RELATIVE_PATH,".m4a".equalsIgnoreCase(extensionOf(displayName))?"Music/VCP":"Movies/VCP"); values.put(MediaStore.MediaColumns.IS_PENDING,1);
                Uri collection=(".m4a".equalsIgnoreCase(extensionOf(displayName))||".mp3".equalsIgnoreCase(extensionOf(displayName)))?MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY):MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
                Uri uri=getContentResolver().insert(collection,values); if(uri==null)return null;
                try(InputStream in=new java.io.FileInputStream(file); OutputStream out=getContentResolver().openOutputStream(uri)){byte[] b=new byte[65536];int n;while((n=in.read(b))>0)out.write(b,0,n);}
                ContentValues done=new ContentValues(); done.put(MediaStore.MediaColumns.IS_PENDING,0); getContentResolver().update(uri,done,null,null); return uri;
            } else {
                File dir=new File(getExternalFilesDir(Environment.DIRECTORY_MOVIES),"VCP"); if(!dir.exists())dir.mkdirs();
                File dest=new File(dir,displayName); try(InputStream in=new java.io.FileInputStream(file);OutputStream out=new FileOutputStream(dest)){byte[] b=new byte[65536];int n;while((n=in.read(b))>0)out.write(b,0,n);}
                return Uri.fromFile(dest);
            }
        } catch(Exception e) { return null; }
    }
    private String extensionOf(String n){int i=n.lastIndexOf('.');return i>=0?n.substring(i):"";}
    private String mimeFor(String n){String e=extensionOf(n).toLowerCase(Locale.ROOT);return ".mp3".equals(e)?"audio/mpeg":".m4a".equals(e)?"audio/mp4":"video/mp4";}
    private void openOutput(Uri uri,boolean audio){try{Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(uri,audio?"audio/mp4":"video/mp4");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);}catch(Exception e){toast("تم حفظ الملف في مجلد VCP.");}}

    private void showProgressScreen() {
        LinearLayout root=column(); root.setBackgroundColor(BG); root.setPadding(dp(22),dp(30),dp(22),dp(22));
        root.addView(text("VCP",30,GOLD,true)); root.addView(text("محرك معالجة الفيديو",20,Color.WHITE,true));
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal); progress.setIndeterminate(true); progress.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));
        LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,dp(8)); pp.topMargin=dp(25); root.addView(progress,pp);
        status=text("جارٍ تنفيذ العملية محلياً على الهاتف...\nقد تستغرق العملية وقتاً بحسب طول الفيديو وقدرات الجهاز.",14,Color.WHITE,false); status.setPadding(0,dp(20),0,dp(20)); root.addView(status);
        runButton=button("...",false); runButton.setEnabled(false); root.addView(runButton,new LinearLayout.LayoutParams(-1,-2));
        setContentView(root);
    }
    private void toast(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    @Override protected void onDestroy(){super.onDestroy();worker.shutdown();}
}
