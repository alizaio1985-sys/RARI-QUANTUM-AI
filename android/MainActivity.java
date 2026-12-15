package com.rari.quantumai;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.webkit.*;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class MainActivity extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> files;
    private static final String HOST="appassets.androidplatform.net";
    private static final String HOME="https://"+HOST+"/assets/index.html";
    private static final int PICK=42;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root=new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(7,16,32));
        if(android.os.Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v,i)->{
                android.graphics.Insets p=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(p.left,p.top,p.right,p.bottom);return i;
            });
        }
        web=new WebView(this);
        web.setBackgroundColor(Color.rgb(7,16,32));
        root.addView(web,new FrameLayout.LayoutParams(-1,-1));
        setContentView(root);
        root.requestApplyInsets();
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false); s.setAllowContentAccess(false);
        s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSafeBrowsingEnabled(true);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                Uri u=r.getUrl();
                return !("https".equals(u.getScheme())&&HOST.equals(u.getHost())&&"/assets/index.html".equals(u.getPath()));
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
                Uri u=r.getUrl();
                if(!"https".equals(u.getScheme())||!HOST.equals(u.getHost()))return null;
                if(!"GET".equals(r.getMethod()))return error(405,"Method Not Allowed");
                if("/assets/index.html".equals(u.getPath())){
                    try{return new WebResourceResponse("text/html","UTF-8",getAssets().open("index.html"));}
                    catch(IOException e){return error(404,"Not Found");}
                }
                if("/kraken-public/OHLC".equals(u.getPath()))return kraken(u);
                if("/rari-market/gold-tick".equals(u.getPath()))return fetchMarket("https://biquote.io/api/XAUUSD");
                if("/rari-market/spot".equals(u.getPath()))return fetchMarket("https://xaus.com/api/v1/spot?compact=1");
                if("/rari-market/gold-bars".equals(u.getPath())){
                    String m=u.getQueryParameter("interval");
                    if(!Arrays.asList("1m","5m","15m","30m","1h","4h").contains(m))return error(400,"Bad Request");
                    return fetchMarket("https://biquote.io/api/XAUUSD/ohlc?interval="+m+"&limit=300");
                }
                return error(404,"Not Found");
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams p){
                if(files!=null)files.onReceiveValue(null);
                files=cb;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);
                try{startActivityForResult(i,PICK);return true;}
                catch(Exception e){files.onReceiveValue(null);files=null;return true;}
            }
        });
        web.loadUrl(HOME);
    }
    private WebResourceResponse error(int code,String reason){
        return new WebResourceResponse("application/json","UTF-8",code,reason,
            java.util.Collections.singletonMap("Cache-Control","no-store"),
            new ByteArrayInputStream("{\"error\":\"market data unavailable\"}".getBytes(StandardCharsets.UTF_8)));
    }
    private WebResourceResponse kraken(Uri uri){
        String pair=uri.getQueryParameter("pair"), interval=uri.getQueryParameter("interval");
        if(!"XBTUSD".equals(pair)||!Arrays.asList("1","5","15","30","60","240").contains(interval))return error(400,"Bad Request");
        return fetchMarket("https://api.kraken.com/0/public/OHLC?pair=XBTUSD&interval="+interval);
    }
    private WebResourceResponse fetchMarket(String endpoint){
        HttpURLConnection con=null;
        try{
            URL url=new URL(endpoint);
            con=(HttpURLConnection)url.openConnection();con.setConnectTimeout(6000);con.setReadTimeout(8000);
            con.setInstanceFollowRedirects(false);con.setRequestProperty("Accept","application/json");
            if(con.getResponseCode()!=200)return error(502,"Bad Gateway");
            byte[] result;
            try(InputStream in=con.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[8192];int n,total=0;
                while((n=in.read(b))!=-1){total+=n;if(total>2000000)return error(502,"Bad Gateway");out.write(b,0,n);}
                result=out.toByteArray();
            }
            return new WebResourceResponse("application/json","UTF-8",new ByteArrayInputStream(result));
        }catch(Exception e){return error(502,"Bad Gateway");}
        finally{if(con!=null)con.disconnect();}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==PICK&&files!=null){Uri[] u=result==RESULT_OK&&data!=null&&data.getData()!=null?new Uri[]{data.getData()}:null;files.onReceiveValue(u);files=null;}
    }
    @Override protected void onPause(){if(web!=null)web.onPause();super.onPause();}
    @Override protected void onResume(){super.onResume();if(web!=null)web.onResume();}
    @Override protected void onDestroy(){if(files!=null){files.onReceiveValue(null);files=null;}if(web!=null){web.destroy();web=null;}super.onDestroy();}
}
