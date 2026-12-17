#!/usr/bin/env python3
import re
import shutil
from pathlib import Path

ROOT = Path("extracted/vcp_stage/android")
JAVA_OLD = ROOT / "app/src/main/java/com/vcp/videocutterpremium/MainActivity.java"
JAVA_NEW = ROOT / "app/src/main/java/com/vcp/videocutter/MainActivity.java"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
GRADLE = ROOT / "app/build.gradle"

def replace_once(text, old, new, label):
    n = text.count(old)
    if n != 1:
        raise SystemExit(f"{label}: expected exactly one match, got {n}")
    return text.replace(old, new, 1)

src = JAVA_OLD.read_text(encoding="utf-8")
src = replace_once(src, "package com.vcp.videocutterpremium;", "package com.vcp.videocutter;", "Java package")
src = replace_once(src, 'private static final String APP_VERSION = "0.8.1";',
                    'private static final String APP_VERSION = "0.8.2";', "App version")

# Modern six-theme palette, applied globally before every screen is created.
pattern = r"    private void applyAppearance\(\) \{.*?\n    \}"
theme_method = '''    private void applyAppearance() {
        String theme=getSharedPreferences("vcp",MODE_PRIVATE).getString("theme","obsidian_gold");
        switch(theme) {
            case "midnight_violet":
                BG=Color.rgb(17,18,31); PANEL=Color.rgb(38,32,58); GOLD=Color.rgb(177,140,255);
                MAIN_TEXT=Color.WHITE; MUTED_TEXT=Color.rgb(190,184,210); break;
            case "ocean_blue":
                BG=Color.rgb(13,25,40); PANEL=Color.rgb(24,45,68); GOLD=Color.rgb(56,189,248);
                MAIN_TEXT=Color.WHITE; MUTED_TEXT=Color.rgb(183,207,225); break;
            case "emerald":
                BG=Color.rgb(12,29,25); PANEL=Color.rgb(24,51,43); GOLD=Color.rgb(16,185,129);
                MAIN_TEXT=Color.WHITE; MUTED_TEXT=Color.rgb(179,211,197); break;
            case "rose_quartz":
                BG=Color.rgb(35,21,31); PANEL=Color.rgb(59,35,49); GOLD=Color.rgb(244,114,182);
                MAIN_TEXT=Color.WHITE; MUTED_TEXT=Color.rgb(226,190,208); break;
            case "arctic_silver":
                BG=Color.rgb(25,31,40); PANEL=Color.rgb(42,52,66); GOLD=Color.rgb(180,200,220);
                MAIN_TEXT=Color.WHITE; MUTED_TEXT=Color.rgb(194,204,216); break;
            case "obsidian_gold":
            default:
                BG=Color.rgb(24,25,34); PANEL=Color.rgb(43,45,57); GOLD=Color.rgb(239,198,61);
                MAIN_TEXT=Color.WHITE; MUTED_TEXT=Color.LTGRAY; break;
        }
    }'''
src, n = re.subn(pattern, theme_method, src, count=1, flags=re.S)
if n != 1: raise SystemExit("applyAppearance replacement failed")

# Remove the broken icon selector UI entirely.
icon_pattern = r'        root\.addView\(text\("أيقونة التطبيق".*?        \}\);\n'
src, n = re.subn(icon_pattern, "", src, count=1, flags=re.S)
if n != 1: raise SystemExit("icon picker UI not found")

# Replace old 3-state appearance selector with persistent modern themes.
old_theme = '''        String theme=getSharedPreferences("vcp",MODE_PRIVATE).getString("theme","dark");
        List<String> themes=Arrays.asList("داكن","فاتح","حسب إعدادات الجهاز");
        Spinner appearance=dropdown(themes,theme.equals("light")?1:theme.equals("system")?2:0);
        root.addView(appearance,new LinearLayout.LayoutParams(-1,dp(52)));
        appearance.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){ boolean first=true; public void onItemSelected(AdapterView<?> p,View v,int pos,long id){if(first){first=false;return;}getSharedPreferences("vcp",MODE_PRIVATE).edit().putString("theme",pos==1?"light":pos==2?"system":"dark").apply();recreate();} public void onNothingSelected(AdapterView<?> p){} });'''
new_theme = '''        root.addView(text("ثيمات التطبيق",15,MAIN_TEXT,true));
        String[] themeKeys={"midnight_violet","obsidian_gold","ocean_blue","emerald","rose_quartz","arctic_silver"};
        List<String> themes=Arrays.asList("Midnight Violet • بنفسجي ليلي","Obsidian Gold • ذهبي داكن","Ocean Blue • أزرق محيطي","Emerald • زمردي","Rose Quartz • وردي","Arctic Silver • فضي قطبي");
        String theme=getSharedPreferences("vcp",MODE_PRIVATE).getString("theme","obsidian_gold");
        int selectedTheme=1;
        for(int i=0;i<themeKeys.length;i++) if(themeKeys[i].equals(theme)) selectedTheme=i;
        Spinner appearance=dropdown(themes,selectedTheme);
        root.addView(appearance,new LinearLayout.LayoutParams(-1,dp(52)));
        appearance.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){ boolean first=true; public void onItemSelected(AdapterView<?> p,View v,int pos,long id){if(first){first=false;return;}getSharedPreferences("vcp",MODE_PRIVATE).edit().putString("theme",themeKeys[pos]).apply();recreate();} public void onNothingSelected(AdapterView<?> p){} });'''
src = replace_once(src, old_theme, new_theme, "theme selector")

# Replace external app-store rating with local test-only support/rating.
old_like = '''        Button like=button("أعجبني التطبيق",false); root.addView(like,new LinearLayout.LayoutParams(-1,-2));
        like.setOnClickListener(v->openStoreRating());'''
new_like = '''        Button donate=button("☕ ادعم المطور",false); root.addView(donate,new LinearLayout.LayoutParams(-1,-2));
        donate.setOnClickListener(v->showLocalNotice("ادعم المطور ☕","شكراً لدعمك ❤️ — ميزة التبرع ستتوفر قريباً."));
        Button like=button("الدعم والتقييم",false); root.addView(like,new LinearLayout.LayoutParams(-1,-2));
        like.setOnClickListener(v->showLocalNotice("الدعم والتقييم","شكراً لاستخدام VCP. خيارات الدعم والتقييم ستتوفر قريباً."));'''
src = replace_once(src, old_like, new_like, "local settings support buttons")

# Add local donation button to the home screen.
home_anchor = '''        folderCard.setOnClickListener(v->showLibrary("الكل"));
        LinearLayout.LayoutParams folderParams=new LinearLayout.LayoutParams(-1,-2); folderParams.topMargin=dp(12); root.addView(folderCard,folderParams);
        setContentView(scroll);'''
home_repl = '''        folderCard.setOnClickListener(v->showLibrary("الكل"));
        LinearLayout.LayoutParams folderParams=new LinearLayout.LayoutParams(-1,-2); folderParams.topMargin=dp(12); root.addView(folderCard,folderParams);
        Button donate=button("☕ ادعم المطور",false);
        LinearLayout.LayoutParams donateParams=new LinearLayout.LayoutParams(-1,-2); donateParams.topMargin=dp(12);
        donate.setOnClickListener(v->showLocalNotice("ادعم المطور ☕","شكراً لدعمك ❤️ — ميزة التبرع ستتوفر قريباً."));
        root.addView(donate,donateParams);
        setContentView(scroll);'''
src = replace_once(src, home_anchor, home_repl, "home donation button")

# Remove icon-changing implementation and market-link rating implementation.
src, n = re.subn(r'    private void activateAppIcon\(String style\) \{.*?\n    \}\n', "", src, count=1, flags=re.S)
if n != 1: raise SystemExit("activateAppIcon method not found")
src, n = re.subn(r'    private void openStoreRating\(\) \{.*?\n    \}\n', "", src, count=1, flags=re.S)
if n != 1: raise SystemExit("openStoreRating method not found")
notice = '''    private void showLocalNotice(String title,String message) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setPositiveButton("حسناً",null).show();
    }
'''
src = replace_once(src, "    private void openFeedbackMail(String subject) {", notice + "    private void openFeedbackMail(String subject) {", "local notice helper")

# Critical crash: delete-segments editor had two labels but only one default value.
old_delete_ui = '''            case "delete_segment": labels=new String[]{"أجزاء الحذف (بداية-نهاية) بالثواني","مثال: 5-15,120-150,520-550"}; defaults=new String[]{"5-15,120-150,520-550"}; break;'''
new_delete_ui = '''            case "delete_segment": labels=new String[]{"أجزاء الحذف (بداية-نهاية) بالثواني — مثال: 5-15,120-150,520-550"}; defaults=new String[]{"5-15,120-150,520-550"}; break;'''
src = replace_once(src, old_delete_ui, new_delete_ui, "delete editor input count")

# Preview logic must parse the first deletion range from the single comma-separated field.
old_preview = '''            else if(selectedOperation.equals("trim")||selectedOperation.equals("delete_segment")||selectedOperation.equals("gif")){
                start=number(editorInputs.get(0).getText().toString(),-1);
                end=number(editorInputs.get(1).getText().toString(),-1);
            } else if(selectedOperation.equals("split")) start=0;'''
new_preview = '''            else if(selectedOperation.equals("delete_segment")) {
                if(editorInputs.isEmpty()) { toast("أدخل فترة واحدة على الأقل للحذف."); return; }
                String raw=editorInputs.get(0).getText().toString().trim();
                String firstRange=raw.split(",")[0].trim();
                String[] pair=firstRange.split("-");
                if(pair.length!=2) { toast("اكتب الفترة بالشكل بداية-نهاية."); return; }
                start=number(pair[0].trim(),-1); end=number(pair[1].trim(),-1);
            } else if(selectedOperation.equals("trim")||selectedOperation.equals("gif")){
                if(editorInputs.size()<2) { toast("أدخل وقت البداية والنهاية."); return; }
                start=number(editorInputs.get(0).getText().toString(),-1);
                end=number(editorInputs.get(1).getText().toString(),-1);
            } else if(selectedOperation.equals("split")) start=0;'''
src = replace_once(src, old_preview, new_preview, "delete preview indexing")

# Read duration from the copied input itself; do not depend on VideoView's async prepared callback.
duration_helper = '''    private double readDurationSeconds(String path) throws Exception {
        MediaMetadataRetriever retriever=new MediaMetadataRetriever();
        try {
            retriever.setDataSource(path);
            String value=retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if(value==null) throw new Exception("تعذر قراءة مدة الفيديو.");
            long millis=Long.parseLong(value);
            if(millis<=0) throw new Exception("مدة الفيديو غير صالحة.");
            return millis/1000.0;
        } finally {
            try { retriever.release(); } catch(Exception ignored) { }
        }
    }
'''
src = replace_once(src, "    private void processSingle(List<EditText> es) throws Exception {", duration_helper + "    private void processSingle(List<EditText> es) throws Exception {", "duration reader helper")
src = replace_once(src, "                double totalDuration=durationSeconds();", "                double totalDuration=readDurationSeconds(p);", "delete duration source")

# Keep displayed version information consistent with the new build.
src = src.replace("0.5.4", "0.8.2").replace("Build Number: 14", "Build Number: 18")

JAVA_NEW.parent.mkdir(parents=True, exist_ok=True)
JAVA_NEW.write_text(src, encoding="utf-8")
JAVA_OLD.unlink()
for parent in [JAVA_OLD.parent, JAVA_OLD.parent.parent]:
    try: parent.rmdir()
    except OSError: pass

# One stable launcher activity only. This eliminates launcher alias switching.
manifest = MANIFEST.read_text(encoding="utf-8")
manifest, n = re.subn(r'\s*<activity-alias\b.*?</activity-alias>', '', manifest, flags=re.S)
if n != 4: raise SystemExit(f"Expected 4 launcher aliases, removed {n}")
activity_pattern = r'(<activity\s+android:name="\.MainActivity"[\s\S]*?android:exported="true")\s*/>'
activity_repl = r'''\1>
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>'''
manifest, n = re.subn(activity_pattern, activity_repl, manifest, count=1)
if n != 1: raise SystemExit("Could not attach launcher intent filter to MainActivity")
MANIFEST.write_text(manifest, encoding="utf-8")

# Align the package identity with the VCP project specification.
gradle = GRADLE.read_text(encoding="utf-8")
gradle = replace_once(gradle, "namespace 'com.vcp.videocutterpremium'", "namespace 'com.vcp.videocutter'", "Gradle namespace")
gradle = replace_once(gradle, "applicationId 'com.vcp.videocutterpremium'", "applicationId 'com.vcp.videocutter'", "Gradle applicationId")
gradle = replace_once(gradle, "versionCode 17", "versionCode 18", "Gradle versionCode")
gradle = replace_once(gradle, "versionName '0.8.1'", "versionName '0.8.2'", "Gradle versionName")
GRADLE.write_text(gradle, encoding="utf-8")

# Fail fast if the known crash paths or icon switching remain.
check = JAVA_NEW.read_text(encoding="utf-8")
assert "editorInputs.get(1)" not in check[check.index('else if(selectedOperation.equals("delete_segment"))'):check.index('else if(selectedOperation.equals("split"))')]
assert 'case "delete_segment": labels=new String[]{"أجزاء الحذف' in check
assert "private void activateAppIcon" not in check
assert "openStoreRating" not in check
assert "showLocalNotice" in check
assert check.count('private void applyAppearance()') == 1
assert manifest.count('android.intent.action.MAIN') == 1
assert manifest.count('android.intent.category.LAUNCHER') == 1
assert "activity-alias" not in manifest
print("VCP 0.8.2 patch applied and static assertions passed.")
