package com.dongho74s.carrotcar;
import android.app.Activity; import android.os.*; import android.webkit.*; import android.view.KeyEvent; import android.graphics.Color;
import android.bluetooth.*; import android.bluetooth.le.*; import android.content.*; import android.content.pm.PackageManager;
import java.util.*; import java.io.*; import java.net.*; import android.net.Uri; import android.provider.Settings; import android.location.*;
public class MainActivity extends Activity {
 WebView w; BluetoothAdapter adapter; BluetoothLeScanner scanner; BluetoothGatt gatt; boolean scanning=false;
 Handler handler=new Handler(Looper.getMainLooper()); String pendingUpdateUrl=null; boolean downloading=false;
 void js(String code){ handler.post(()->{ if(w!=null) w.evaluateJavascript(code,null); }); }
 String esc(String s){ return s==null?"":s.replace("\\","\\\\").replace("'","\\'").replace("\n","\\n").replace("\r",""); }
 void status(String st,String detail){ js("window.b1Status&&b1Status('"+esc(st)+"','"+esc(detail)+"')"); }
 boolean hasPerms(){
   if(Build.VERSION.SDK_INT>=31) return checkSelfPermission("android.permission.BLUETOOTH_SCAN")==PackageManager.PERMISSION_GRANTED && checkSelfPermission("android.permission.BLUETOOTH_CONNECT")==PackageManager.PERMISSION_GRANTED;
   return checkSelfPermission("android.permission.ACCESS_FINE_LOCATION")==PackageManager.PERMISSION_GRANTED;
 }
 void askPerms(){
   if(Build.VERSION.SDK_INT>=31) requestPermissions(new String[]{"android.permission.BLUETOOTH_SCAN","android.permission.BLUETOOTH_CONNECT"},7);
   else requestPermissions(new String[]{"android.permission.ACCESS_FINE_LOCATION"},7);
 }
 public class B1Bridge {
  @JavascriptInterface public void scan(){
   if(!hasPerms()){ askPerms(); status("권한 필요","블루투스 권한을 허용한 뒤 다시 눌러주세요."); return; }
   BluetoothManager bm=(BluetoothManager)getSystemService(Context.BLUETOOTH_SERVICE);
   adapter=bm==null?null:bm.getAdapter();
   if(adapter==null||!adapter.isEnabled()){ status("블루투스 꺼짐","폰 블루투스를 켜주세요."); return; }
   scanner=adapter.getBluetoothLeScanner();
   if(scanner==null){ status("스캔 불가","이 폰에서 BLE 스캔을 쓸 수 없어요."); return; }
   status("B1 찾는 중","주변 블루투스 기기를 찾고 있어요. 목록에서 B1을 눌러주세요.");
   scanning=true;
   try{ scanner.startScan(scanCb); }catch(SecurityException e){ status("권한 필요","블루투스 권한을 허용해주세요."); return; }
   handler.postDelayed(()->{ if(scanning){ scanning=false; try{scanner.stopScan(scanCb);}catch(Exception e){} status("찾기 끝","목록에 없으면 B1 전원을 확인하고 다시 찾아주세요."); } },15000);
  }
  @JavascriptInterface public void connect(String addr){
   if(!hasPerms()){ askPerms(); return; }
   try{
     if(scanning&&scanner!=null){ scanning=false; scanner.stopScan(scanCb); }
     BluetoothManager bm=(BluetoothManager)getSystemService(Context.BLUETOOTH_SERVICE);
     adapter=bm.getAdapter();
     BluetoothDevice dev=adapter.getRemoteDevice(addr);
     status("연결 중",addr);
     if(gatt!=null){ gatt.close(); gatt=null; }
     gatt=dev.connectGatt(MainActivity.this,false,gattCb);
   }catch(Exception e){ status("연결 실패",String.valueOf(e.getMessage())); }
  }
  @JavascriptInterface public void disconnect(){
   try{ if(gatt!=null){ gatt.disconnect(); gatt.close(); gatt=null; } }catch(Exception e){}
   status("연결 안 됨","B1 연결을 끊었어요.");
  }
 }
 ScanCallback scanCb=new ScanCallback(){
  public void onScanResult(int type,ScanResult r){
   try{
     BluetoothDevice d=r.getDevice(); String name=null;
     try{ name=d.getName(); }catch(SecurityException e){}
     if(name==null&&r.getScanRecord()!=null) name=r.getScanRecord().getDeviceName();
     String addr=d.getAddress();
     js("window.b1Device&&b1Device('"+esc(name==null?"":name)+"','"+esc(addr)+"',"+r.getRssi()+")");
   }catch(Exception e){}
  }
  public void onScanFailed(int code){ scanning=false; status("찾기 실패","오류 코드 "+code); }
 };
 BluetoothGattCallback gattCb=new BluetoothGattCallback(){
  public void onConnectionStateChange(BluetoothGatt g,int st,int newState){
   if(newState==BluetoothProfile.STATE_CONNECTED){ status("B1 연결됨","서비스를 확인하고 있어요."); try{g.discoverServices();}catch(SecurityException e){} }
   else if(newState==BluetoothProfile.STATE_DISCONNECTED){ status("연결 끊김","B1 연결이 끊겼어요."); }
  }
  public void onServicesDiscovered(BluetoothGatt g,int st){
   int n=0; try{ n=g.getServices().size(); }catch(Exception e){}
   status("B1 연결됨","서비스 "+n+"개를 찾았어요. 실기기 확인 전이에요.");
  }
 };

 void updateJs(String st,int pct){ js("window.updateStatus&&updateStatus('"+esc(st)+"',"+pct+")"); }
 void startUpdate(String url){
   if(downloading) return;
   if(Build.VERSION.SDK_INT>=26 && !getPackageManager().canRequestPackageInstalls()){
     pendingUpdateUrl=url;
     updateJs("설치 허용이 필요해요. 설정에서 이 앱의 설치를 허용하고 돌아오면 바로 이어서 받아요.",-1);
     try{ startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:"+getPackageName()))); }catch(Exception e){ updateJs("설정 화면을 열지 못했어요.",-2); }
     return;
   }
   downloading=true; updateJs("새 버전을 받고 있어요… 0%",0);
   new Thread(()->{
     try{
       File out=new File(getCacheDir(),"update.apk");
       URL u=new URL(url); HttpURLConnection c=null;
       for(int i=0;i<6;i++){ c=(HttpURLConnection)u.openConnection(); c.setInstanceFollowRedirects(false); c.setConnectTimeout(15000); c.setReadTimeout(30000); int code=c.getResponseCode();
         if(code>=300&&code<400){ String loc=c.getHeaderField("Location"); c.disconnect(); u=new URL(u,loc); continue; } break; }
       long total=c.getContentLengthLong();
       try(InputStream in=c.getInputStream(); FileOutputStream fos=new FileOutputStream(out)){
         byte[] buf=new byte[65536]; long done=0; int n,last=-1;
         while((n=in.read(buf))>0){ fos.write(buf,0,n); done+=n;
           int pct=total>0?(int)(done*100/total):-1;
           if(pct!=last){ last=pct; updateJs("새 버전을 받고 있어요… "+(pct>=0?pct+"%":(done/1048576)+"MB"),pct); } }
       }
       downloading=false;
       handler.post(()->{
         updateJs("받았어요. 설치 화면을 열게요. 설치 버튼만 눌러주세요.",100);
         Uri uri=Uri.parse("content://com.dongho74s.carrotcar.apkprovider/update.apk");
         Intent it=new Intent(Intent.ACTION_VIEW);
         it.setDataAndType(uri,"application/vnd.android.package-archive");
         it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
         try{ startActivity(it); }catch(Exception e){ updateJs("설치 화면을 열지 못했어요: "+e.getMessage(),-2); }
       });
     }catch(Exception e){ downloading=false; updateJs("받지 못했어요. 인터넷을 확인하고 다시 눌러주세요.",-2); }
   }).start();
 }
 public class UpdateBridge {
  @JavascriptInterface public void download(String url){ handler.post(()->startUpdate(url)); }
 }

 public class HttpBridge {
  // 앱에서 직접 POST (Origin 없음 = 앱 요청). 웹당근 설정 저장이 OBD 설정까지 되게 한다.
  @JavascriptInterface public void postJson(final String url, final String body, final int id){ postJsonWait(url,body,id,10000); }
  // 원격시동은 문 잠금과 차 깨우기까지 기다린다
  @JavascriptInterface public void postJsonWait(final String url, final String body, final int id, final int readMs){
   new Thread(()->{
     int status=0; String text="";
     try{
       HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
       c.setRequestMethod("POST"); c.setConnectTimeout(8000); c.setReadTimeout(readMs);
       c.setDoOutput(true); c.setRequestProperty("Content-Type","application/json");
       byte[] b=body.getBytes("UTF-8");
       try(OutputStream os=c.getOutputStream()){ os.write(b); }
       status=c.getResponseCode();
       InputStream in=status>=400?c.getErrorStream():c.getInputStream();
       if(in!=null){ try(InputStream is=in; ByteArrayOutputStream bos=new ByteArrayOutputStream()){
         byte[] buf=new byte[8192]; int n; while((n=is.read(buf))>0) bos.write(buf,0,n);
         text=bos.toString("UTF-8"); } }
       c.disconnect();
     }catch(Exception e){ text="{\"ok\":false,\"error\":\""+String.valueOf(e.getMessage()).replace("\"","'")+"\"}"; }
     final int st=status; final String tx=text;
     js("window.wsNativeResult&&wsNativeResult("+id+","+st+",'"+esc(tx)+"')");
   }).start();
  }
 }

 public class NavBridge {
  // 내차 위치 찾기: 지도 앱 길안내 열기 + 폰 위치(차까지 거리 계산용)
  @JavascriptInterface public void openUrl(final String url){
   handler.post(()->{ try{ Intent it=new Intent(Intent.ACTION_VIEW,Uri.parse(url)); it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(it); }catch(Exception e){} });
  }
  @JavascriptInterface public void myLocation(){
   handler.post(()->{
     if(checkSelfPermission("android.permission.ACCESS_FINE_LOCATION")!=PackageManager.PERMISSION_GRANTED
        && checkSelfPermission("android.permission.ACCESS_COARSE_LOCATION")!=PackageManager.PERMISSION_GRANTED){
       requestPermissions(new String[]{"android.permission.ACCESS_FINE_LOCATION","android.permission.ACCESS_COARSE_LOCATION"},9);
       js("window.myLocationResult&&myLocationResult(NaN,NaN,'permission')"); return; }
     try{
       LocationManager lm=(LocationManager)getSystemService(Context.LOCATION_SERVICE);
       Location best=null;
       for(String prov:new String[]{LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER,LocationManager.PASSIVE_PROVIDER}){
         try{ Location l=lm.getLastKnownLocation(prov); if(l!=null&&(best==null||l.getTime()>best.getTime())) best=l; }catch(Exception e){}
       }
       if(best!=null) js("window.myLocationResult&&myLocationResult("+best.getLatitude()+","+best.getLongitude()+",'')");
       // 최신 위치 한 번 더 요청 (있으면 갱신)
       LocationListener once=new LocationListener(){
         public void onLocationChanged(Location l){ js("window.myLocationResult&&myLocationResult("+l.getLatitude()+","+l.getLongitude()+",'')");
           try{ lm.removeUpdates(this); }catch(Exception e){} }
         public void onProviderDisabled(String p){}
         public void onProviderEnabled(String p){}
         public void onStatusChanged(String p,int st,Bundle ex){}
       };
       boolean asked=false;
       for(String prov:new String[]{LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER}){
         try{ if(lm.isProviderEnabled(prov)){ lm.requestLocationUpdates(prov,0,0,once); asked=true; } }catch(Exception e){}
       }
       if(best==null&&!asked) js("window.myLocationResult&&myLocationResult(NaN,NaN,'unavailable')");
       handler.postDelayed(()->{ try{ lm.removeUpdates(once); }catch(Exception e){} },15000);
     }catch(Exception e){ js("window.myLocationResult&&myLocationResult(NaN,NaN,'error')"); }
   });
  }
 }
 protected void onResume(){ super.onResume();
   if(pendingUpdateUrl!=null && (Build.VERSION.SDK_INT<26 || getPackageManager().canRequestPackageInstalls())){
     String u=pendingUpdateUrl; pendingUpdateUrl=null; startUpdate(u); } }
 protected void onCreate(Bundle b){ super.onCreate(b);
  w=new WebView(this); w.setBackgroundColor(Color.rgb(11,13,16));
  WebSettings s=w.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true);
  s.setAllowFileAccess(true); s.setAllowContentAccess(true);
  s.setAllowUniversalAccessFromFileURLs(true);
  s.setLoadWithOverviewMode(true); s.setUseWideViewPort(true); s.setBuiltInZoomControls(false);
  w.setWebViewClient(new WebViewClient()); w.setWebChromeClient(new WebChromeClient());
  w.addJavascriptInterface(new B1Bridge(),"AndroidB1"); w.addJavascriptInterface(new UpdateBridge(),"AndroidUpdate"); w.addJavascriptInterface(new HttpBridge(),"AndroidHttp"); w.addJavascriptInterface(new NavBridge(),"AndroidNav");
  setContentView(w);
  try{ w.loadUrl("file:///android_asset/index.html"); }
  catch(Exception e){ w.loadData("<body style='background:#0b0d10;color:#fff'>load error</body>","text/html","utf-8"); }
 }
 public boolean onKeyDown(int c,KeyEvent e){ if(c==KeyEvent.KEYCODE_BACK && w!=null && w.canGoBack()){ w.goBack(); return true;} return super.onKeyDown(c,e);} }
