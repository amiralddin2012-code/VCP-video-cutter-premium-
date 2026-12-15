from pathlib import Path
import os, re, xml.etree.ElementTree as ET

root = Path(os.environ["RUNNER_TEMP"]) / "vcp-source"
java = root / "android/app/src/main/java/com/vcp/videocutterpremium/MainActivity.java"
s = java.read_text(encoding="utf-8")

start = s.index('            case "delete_segment": {')
end = s.index('            case "gif": {', start)

replacement = r"""            case "delete_segment": {
                  String raw=val(es,0,"");
                  String[] ranges=raw.split(",",-1);
                  double totalDuration=readDurationSeconds(p);
                  if(totalDuration<=0) throw new Exception("تعذر قراءة مدة ملف الفيديو.");
                  if(ranges.length==0 || ranges.length>10) throw new Exception("أدخل من جزء واحد إلى 10 أجزاء للحذف.");
                  ArrayList<double[]> remove=new ArrayList<>();
                  for(String range:ranges) {
                      String[] pair=range.trim().split("-",-1);
                      if(pair.length!=2) throw new Exception("اكتب الفترات بالشكل بداية-نهاية وافصل بينها بفاصلة.");
                      double a=number(pair[0].trim(),-1), b=number(pair[1].trim(),-1);
                      if(!Double.isFinite(a)||!Double.isFinite(b)||a<0||b<=a||b>totalDuration)
                          throw new Exception("أوقات الحذف غير صحيحة أو تتجاوز مدة الفيديو.");
                      remove.add(new double[]{a,b});
                  }
                  Collections.sort(remove,(x,y)->Double.compare(x[0],y[0]));
                  for(int i=1;i<remove.size();i++)
                      if(remove.get(i)[0]<remove.get(i-1)[1])
                          throw new Exception("توجد فترات متداخلة؛ اجعل كل فترة مستقلة.");
                  ArrayList<double[]> keep=new ArrayList<>();
                  double cursor=0;
                  for(double[] r:remove) {
                      if(r[0]-cursor>0.02) keep.add(new double[]{cursor,r[0]});
                      cursor=Math.max(cursor,r[1]);
                  }
                  if(totalDuration-cursor>0.02) keep.add(new double[]{cursor,totalDuration});
                  if(keep.isEmpty()) throw new Exception("لا يمكن حذف الفيديو كاملاً؛ اترك جزءاً واحداً على الأقل.");

                  ArrayList<File> parts=new ArrayList<>();
                  File list=new File(getCacheDir(),"vcp_delete_concat_"+System.currentTimeMillis()+".txt");
                  File out=newOutput("deleted_segments",".mp4");
                  try {
                      StringBuilder body=new StringBuilder();
                      for(int i=0;i<keep.size();i++) {
                          double[] k=keep.get(i);
                          double length=k[1]-k[0];
                          if(length<=0.02) continue;
                          File part=new File(getCacheDir(),"vcp_delete_part_"+System.currentTimeMillis()+"_"+i+".mp4");
                          execute(new String[]{"-y","-i",p,"-ss",String.format(Locale.US,"%.3f",k[0]),
                              "-t",String.format(Locale.US,"%.3f",length),"-map","0:v:0","-map","0:a?",
                              "-vf","fps=30,format=yuv420p,setpts=PTS-STARTPTS",
                              "-af","aresample=async=1:first_pts=0,asetpts=PTS-STARTPTS",
                              "-c:v","mpeg4","-q:v","3","-threads","1","-c:a","aac","-b:a","160k",
                              "-avoid_negative_ts","make_zero",part.getAbsolutePath()});
                          if(!part.isFile()||part.length()==0) throw new Exception("تعذر إنشاء مقطع فيديو مؤقت.");
                          parts.add(part);
                          body.append("file '").append(part.getAbsolutePath().replace("'","'\\''")).append("'\\n");
                      }
                      if(parts.isEmpty()) throw new Exception("لم يتم إنشاء أي مقطع صالح للاحتفاظ.");
                      try(FileOutputStream fos=new FileOutputStream(list)) {
                          fos.write(body.toString().getBytes("UTF-8")); fos.flush();
                      }
                      execute(new String[]{"-y","-f","concat","-safe","0","-i",list.getAbsolutePath(),
                          "-c:v","mpeg4","-q:v","3","-threads","1","-c:a","aac","-b:a","160k",
                          "-movflags","+faststart",out.getAbsolutePath()});
                      if(!out.isFile()||out.length()==0) throw new Exception("ملف الناتج فارغ أو غير صالح.");
                      generatedFiles.add(out);
                  } finally {
                      for(File part:parts) if(part.exists()) part.delete();
                      if(list.exists()) list.delete();
                      if(!generatedFiles.contains(out)&&out.exists()) out.delete();
                  }
                  break;
              }
"""
s = s[:start] + replacement + s[end:]

helper = """    private double readDurationSeconds(String path) throws Exception {
        MediaMetadataRetriever probe=new MediaMetadataRetriever();
        try {
            probe.setDataSource(path);
            String value=probe.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if(value==null) throw new Exception("تعذر قراءة مدة الفيديو.");
            long millis=Long.parseLong(value);
            return millis>0?millis/1000.0:0;
        } finally { try { probe.release(); } catch(Exception ignored) {} }
    }

"""
marker = "    private void execute(String[] args) throws Exception {"
if marker not in s: raise SystemExit("FFmpeg execute helper not found")
if "readDurationSeconds(String path)" not in s:
    s = s.replace(marker, helper + marker, 1)
if "import android.media.MediaMetadataRetriever;" not in s:
    s = s.replace("import android.", "import android.media.MediaMetadataRetriever;\nimport android.", 1)
java.write_text(s, encoding="utf-8")

# Match the application icon to the actual default-enabled launcher alias.
manifest = root / "android/app/src/main/AndroidManifest.xml"
tree = ET.parse(manifest)
mroot = tree.getroot()
android = "{http://schemas.android.com/apk/res/android}"
app = mroot.find("application")
aliases = app.findall("activity-alias")
if not aliases: raise SystemExit("No launcher aliases found; icon update skipped")
enabled_alias = None
for alias in aliases:
    enabled = alias.get(android+"enabled", "true").lower() != "false"
    if enabled and alias.find("intent-filter") is not None:
        enabled_alias = alias
        break
if enabled_alias is None: raise SystemExit("No enabled launcher alias found")
icon = enabled_alias.get(android+"icon")
if not icon: raise SystemExit("Default launcher alias has no icon")
app.set(android+"icon", icon)
ET.register_namespace("android", "http://schemas.android.com/apk/res/android")
tree.write(manifest, encoding="utf-8", xml_declaration=True)

gradle = root / "android/app/build.gradle"
g = gradle.read_text(encoding="utf-8")
g, count = re.subn(r"""versionName\s+["'][^"']+["']""", 'versionName "0.5.8"', g, count=1)
if count != 1: raise SystemExit("Could not update versionName")
gradle.write_text(g, encoding="utf-8")

# Keep the user-visible About screen and Android package metadata in sync.
# The 0.5.6 archive contains a hard-coded About version independent of Gradle.
for source in root.rglob("*"):
    if not source.is_file() or source.suffix.lower() not in {".java", ".xml", ".kt"}:
        continue
    try:
        data = source.read_text(encoding="utf-8")
    except (UnicodeDecodeError, OSError):
        continue
    original = data
    data = data.replace("0.5.6", "0.5.8").replace("0.5.6", "0.5.8")
    data = re.sub(r'(Build Number\\s*[:：]\\s*)13\\b', r'\\g<1>14', data, flags=re.IGNORECASE)
    data = re.sub(r'(buildNumber\\s*[=:]\\s*)13\\b', r'\\g<1>14', data, flags=re.IGNORECASE)
    if data != original:
        source.write_text(data, encoding="utf-8")

# Ensure Android package metadata advances as well as the displayed version.
g = gradle.read_text(encoding="utf-8")
g, code_count = re.subn(r'(versionCode\\s+)(\\d+)', lambda m: m.group(1) + str(int(m.group(2)) + 1), g, count=1)
if code_count != 1:
    raise SystemExit("Could not increment versionCode")
gradle.write_text(g, encoding="utf-8")
print("VCP 0.5.8 source patch applied; About version/build number synchronized")
