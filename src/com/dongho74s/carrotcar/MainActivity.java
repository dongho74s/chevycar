package com.dongho74s.carrotcar;
import android.app.Activity; import android.os.Bundle; import android.webkit.*; import android.view.KeyEvent; import android.graphics.Color;
public class MainActivity extends Activity {
 WebView w;
 protected void onCreate(Bundle b){ super.onCreate(b);
  w=new WebView(this); w.setBackgroundColor(Color.rgb(11,13,16));
  WebSettings s=w.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true);
  s.setAllowFileAccess(true); s.setAllowContentAccess(true);
  s.setLoadWithOverviewMode(true); s.setUseWideViewPort(true); s.setBuiltInZoomControls(false);
  w.setWebViewClient(new WebViewClient()); w.setWebChromeClient(new WebChromeClient());
  setContentView(w);
  try{ w.loadUrl("file:///android_asset/index.html"); }
  catch(Exception e){ w.loadData("<body style='background:#0b0d10;color:#fff'>load error</body>","text/html","utf-8"); }
 }
 public boolean onKeyDown(int c,KeyEvent e){ if(c==KeyEvent.KEYCODE_BACK && w!=null && w.canGoBack()){ w.goBack(); return true;} return super.onKeyDown(c,e);} }
