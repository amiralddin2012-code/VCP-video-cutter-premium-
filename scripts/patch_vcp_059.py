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
                  ArrayList<double[]> merged=new ArrayList<>();
                  for(double[] r:remove) {
                      if(merged.isEmpty() || r[0]>merged.get(merged.size()-1)[1]+0.02) {
                          merged.add(new double[]{r[0],r[1]});
                      } else {
                          double[] last=merged.get(merged.size()-1);
                          last[1]=Math.max(last[1],r[1]);
                      }
                  }

                  ArrayList<double[]> keep=new ArrayList<>();
                  double cursor=0;
                  for(double[] r:merged) {
                      if(r[0]-cursor>0.02) keep.add(new double[]{cursor,r[0]});
                      cursor=Math.max(cursor,r[1]);
                  }
                  if(totalDuration-cursor>0.02) keep.add(new double[]{cursor,totalDuration});
                  if(keep.isEmpty()) throw new Exception("لا يمكن حذف الفيديو كاملاً؛ اترك جزءاً واحداً على الأقل.");

                  boolean hasAudio=hasAudioTrack(p);
                  ArrayList<File> parts=new ArrayList<>();
                  File list=new File(getCacheDir(),"vcp_delete_concat_"+System.nanoTime()+".txt");
                  File out=newOutput("deleted_segments",".mp4");
                  double expectedDuration=0.0;
                  try {
                      StringBuilder body=new StringBuilder();
                      for(int i=0;i<keep.size();i++) {
                          double[] k=keep.get(i);
                          double length=k[1]-k[0];
                          if(length<=0.02) continue;
                          expectedDuration+=length;
                          File part=new File(getCacheDir(),"vcp_delete_part_"+System.nanoTime()+"_"+i+".mp4");

                          ArrayList<String> cmd=new ArrayList<>(Arrays.asList(
                              "-y","-fflags","+genpts","-i",p,
                              "-ss",String.format(Locale.US,"%.3f",k[0]),
                              "-t",String.format(Locale.US,"%.3f",length),
                              "-map","0:v:0","-map","0:a?",
                              "-vf","fps=30,format=yuv420p,setpts=PTS-STARTPTS",
                              "-c:v","mpeg4","-q:v","3","-threads","1",
                              "-avoid_negative_ts","make_zero"
                          ));
                          if(hasAudio) {
                              cmd.add("-af");
                              cmd.add("aresample=async=1:first_pts=0,asetpts=PTS-STARTPTS");
                              cmd.add("-c:a"); cmd.add("aac");
                              cmd.add("-b:a"); cmd.add("160k");
                          }
                          cmd.add(part.getAbsolutePath());
                          execute(cmd.toArray(new String[0]));
                          if(!part.isFile()||part.length()==0) throw new Exception("تعذر إنشاء مقطع فيديو مؤقت.");
                          parts.add(part);
                          body.append("file '").append(part.getAbsolutePath().replace("'","'\\''")).append("'\\n");
                      }
                      if(parts.isEmpty()) throw new Exception("لم يتم إنشاء أي مقطع صالح للاحتفاظ.");
                      try(FileOutputStream fos=new FileOutputStream(list)) {
                          fos.write(body.toString().getBytes("UTF-8")); fos.flush();
                      }

                      ArrayList<String> join=new ArrayList<>(Arrays.asList(
                          "-y","-fflags","+genpts","-f","concat","-safe","0",
                          "-i",list.getAbsolutePath(),"-map","0:v:0","-map","0:a?",
                          "-c:v","mpeg4","-q:v","3","-threads","1",
                          "-movflags","+faststart"
                      ));
                      if(hasAudio) { join.add("-c:a"); join.add("aac"); join.add("-b:a"); join.add("160k"); }
                      join.add(out.getAbsolutePath());
                      execute(join.toArray(new String[0]));

                      if(!out.isFile()||out.length()==0) throw new Exception("ملف الناتج فارغ أو غير صالح.");
                      double actualDuration=readDurationSeconds(out.getAbsolutePath());
                      double tolerance=Math.max(1.0,expectedDuration*0.05);
                      if(actualDuration<=0 || Math.abs(actualDuration-expectedDuration)>tolerance)
                          throw new Exception("مدة الناتج غير مطابقة للمدة المتوقعة؛ لم يتم اعتماد الملف.");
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

    private boolean hasAudioTrack(String path) throws Exception {
        MediaMetadataRetriever probe=new MediaMetadataRetriever();
        try {
            probe.setDataSource(path);
            return "yes".equalsIgnoreCase(probe.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO));
        } finally { try { probe.release(); } catch(Exception ignored) {} }
    }

"""
marker = "    private void execute(String[] args) throws Exception {"
if marker not in s: raise SystemExit("FFmpeg execute helper not found")
if "readDurationSeconds(String path)" not in s:
    s = s.replace(marker, helper + marker, 1)
if "import android.media.MediaMetadataRetriever;" not in s:
    s = s.replace("import android.", "import android.media.MediaMetadataRetriever;\\nimport android.", 1)
java.write_text(s, encoding="utf-8")

manifest = root / "android/app/src/main/AndroidManifest.xml"
tree = ET.parse(manifest)
mroot = tree.getroot()
android = "{http://schemas.android.com/apk/res/android}"
app = mroot.find("application")
aliases = app.findall("activity-alias")
if not aliases: raise SystemExit("No launcher aliases found; icon update skipped")
enabled_alias = next((a for a in aliases if a.get(android+"enabled", "true").lower() != "false" and a.find("intent-filter") is not None), None)
if enabled_alias is None: raise SystemExit("No enabled launcher alias found")
icon = enabled_alias.get(android+"icon")
if not icon: raise SystemExit("Default launcher alias has no icon")
app.set(android+"icon", icon)
ET.register_namespace("android", "http://schemas.android.com/apk/res/android")
tree.write(manifest, encoding="utf-8", xml_declaration=True)

gradle = root / "android/app/build.gradle"
g = gradle.read_text(encoding="utf-8")
g, count = re.subn(r"""versionName\\s+["'][^"']+["']""", 'versionName "0.5.9"', g, count=1)
if count != 1: raise SystemExit("Could not update versionName")
g, code_count = re.subn(r'(versionCode\\s+)(\\d+)', r'\\g<1>59', g, count=1)
if code_count != 1: raise SystemExit("Could not set versionCode 59")
gradle.write_text(g, encoding="utf-8")

for source in root.rglob("*"):
    if not source.is_file() or source.suffix.lower() not in {".java", ".xml", ".kt"}:
        continue
    try:
        data = source.read_text(encoding="utf-8")
    except (UnicodeDecodeError, OSError):
        continue
    original = data
    data = data.replace("0.5.6", "0.5.9").replace("0.5.8", "0.5.9")
    data = re.sub(r'(Build Number\\s*[:：]\\s*)13\\b', r'\\g<1>15', data, flags=re.IGNORECASE)
    data = re.sub(r'(buildNumber\\s*[=:]\\s*)13\\b', r'\\g<1>15', data, flags=re.IGNORECASE)
    if data != original:
        source.write_text(data, encoding="utf-8")

print("VCP 0.5.9 multi-range deletion patch applied")
