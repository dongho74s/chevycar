package com.dongho74s.carrotcar;
import android.app.Activity; import android.os.*; import android.webkit.*; import android.view.KeyEvent; import android.graphics.Color;
import android.bluetooth.*; import android.bluetooth.le.*; import android.content.*; import android.content.pm.PackageManager;
import java.util.*;
public class MainActivity extends Activity {
 WebView w; BluetoothAdapter adapter; BluetoothLeScanner scanner; BluetoothGatt gatt; boolean scanning=false;
 Handler handler=new Handler(Looper.getMainLooper());
 void js(String code){ handler.post(()->{ if(w!=null) w.evaluateJavascript(code,null); }); }
 String esc(String s){ return s==null?"":s.replace("\\","\\\\").replace("'","\\'"); }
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
 protected void onCreate(Bundle b){ super.onCreate(b);
  w=new WebView(this); w.setBackgroundColor(Color.rgb(11,13,16));
  WebSettings s=w.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true);
  s.setAllowFileAccess(true); s.setAllowContentAccess(true);
  s.setAllowUniversalAccessFromFileURLs(true);
  s.setLoadWithOverviewMode(true); s.setUseWideViewPort(true); s.setBuiltInZoomControls(false);
  w.setWebViewClient(new WebViewClient()); w.setWebChromeClient(new WebChromeClient());
  w.addJavascriptInterface(new B1Bridge(),"AndroidB1");
  setContentView(w);
  try{ w.loadUrl("file:///android_asset/index.html"); }
  catch(Exception e){ w.loadData("<body style='background:#0b0d10;color:#fff'>load error</body>","text/html","utf-8"); }
 }
 public boolean onKeyDown(int c,KeyEvent e){ if(c==KeyEvent.KEYCODE_BACK && w!=null && w.canGoBack()){ w.goBack(); return true;} return super.onKeyDown(c,e);} }
