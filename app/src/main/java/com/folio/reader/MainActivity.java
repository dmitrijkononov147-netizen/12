package com.folio.reader;

import android.app.Activity;
import android.os.Bundle;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.Html;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    static final String HOST="ru.wikisource.org", API="https://"+HOST+"/w/api.php?format=json&formatversion=2&";
    static final int BG=0xff111816, PANEL=0xff202b27, INK=0xffedf0e9, MUTED=0xffaab9af, GREEN=0xffbde5cc;
    final ExecutorService io=Executors.newFixedThreadPool(2);
    LinearLayout root, list; EditText input; WebView reader; String current="", query=""; boolean savedTab=false;
    int generation=0, zoom=110;
    android.content.SharedPreferences prefs;
    @Override public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("folio",MODE_PRIVATE);zoom=prefs.getInt("zoom",110);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);home();}
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable rounded(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
    TextView button(String s,Runnable fn){TextView t=text(s,15,GREEN);t.setGravity(Gravity.CENTER);t.setPadding(dp(12),dp(12),dp(12),dp(12));t.setBackground(rounded(PANEL,12));t.setOnClickListener(v->fn.run());return t;}
    void base(){root=vertical();root.setPadding(dp(18),dp(12),dp(18),dp(12));root.setBackgroundColor(BG);setContentView(root);}
    void gap(LinearLayout l,int h){l.addView(new View(this),new LinearLayout.LayoutParams(1,dp(h)));}
    void home(){
        savePosition();if(reader!=null){reader.destroy();reader=null;} current="";generation++;base();
        TextView brand=text("Folio",34,INK);brand.setTypeface(Typeface.create("serif",Typeface.NORMAL));root.addView(brand);
        root.addView(text("Открытая библиотека  /  Русский язык",13,MUTED));gap(root,18);
        LinearLayout tabs=horizontal();tabs.addView(button("Каталог",()->{savedTab=false;home();}),new LinearLayout.LayoutParams(0,dp(48),1));tabs.addView(button("Мои книги",()->{savedTab=true;home();}),new LinearLayout.LayoutParams(0,dp(48),1));root.addView(tabs);gap(root,14);
        if(!savedTab){LinearLayout search=horizontal();input=new EditText(this);input.setSingleLine(true);input.setHint("Название или автор");input.setTextColor(INK);input.setHintTextColor(MUTED);input.setTextSize(16);input.setPadding(dp(12),0,dp(8),0);input.setBackground(rounded(PANEL,12));input.setText(query);input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
            search.addView(input,new LinearLayout.LayoutParams(0,dp(50),1));search.addView(button("Найти",()->search(input.getText().toString())),new LinearLayout.LayoutParams(-2,dp(50)));root.addView(search);
            input.setOnEditorActionListener((v,a,e)->{search(input.getText().toString());return true;});gap(root,14);}
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);list=vertical();scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(savedTab){showSaved();}else if(!query.isEmpty()){search(query);}else{list.addView(text("Начните с классики",20,INK));gap(list,10);for(String s:new String[]{"Достоевский — Белые ночи","Толстой — Смерть Ивана Ильича","Гоголь — Шинель","Платон — Апология Сократа","Гессе — Демиан"}){String q=s.substring(s.indexOf("—")+2);row(s,"Поиск в Викитеке",()->{input.setText(q);search(q);});}gap(list,10);list.addView(text("Книги предоставляются Викитекой. Некоторые переводы и современные произведения отсутствуют.",13,MUTED));}
    }
    void row(String title,String desc,Runnable click){LinearLayout card=vertical();card.setPadding(dp(15),dp(14),dp(15),dp(14));card.setBackground(rounded(PANEL,16));TextView t=text(title,18,INK);card.addView(t);gap(card,5);TextView d=text(desc,13,MUTED);d.setMaxLines(3);card.addView(d);card.setOnClickListener(v->click.run());list.addView(card,new LinearLayout.LayoutParams(-1,-2));gap(list,10);}
    String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
    JSONObject request(String tail)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(API+tail).openConnection();c.setConnectTimeout(15000);c.setReadTimeout(25000);c.setRequestProperty("User-Agent","FolioReader/0.1 (Android; Wikisource reader)");try{if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream()){return new JSONObject(read(in));}}finally{c.disconnect();}}
    String read(InputStream in)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){b.write(buf,0,n);if(b.size()>24000000)throw new IOException("Слишком большая страница");}return new String(b.toByteArray(),StandardCharsets.UTF_8);}
    void search(String raw){query=raw.trim();if(query.isEmpty())return;((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(),0);int id=++generation;String q=query;list.removeAllViews();list.addView(text("Ищем книги…",16,MUTED));
        io.execute(()->{try{JSONArray hits=request("action=query&list=search&srnamespace=0&srlimit=35&srsearch="+enc(q)).getJSONObject("query").getJSONArray("search");runOnUiThread(()->{if(id!=generation)return;list.removeAllViews();if(hits.length()==0){list.addView(text("Ничего не найдено. Попробуйте другое название.",16,MUTED));}for(int i=0;i<hits.length();i++){JSONObject h=hits.optJSONObject(i);if(h==null)continue;String title=h.optString("title");String snippet=Html.fromHtml(h.optString("snippet"),0).toString();row(title,snippet,()->open(title));}});}catch(Exception e){runOnUiThread(()->{if(id!=generation)return;list.removeAllViews();row("Не удалось загрузить каталог","Проверьте интернет и повторите.",()->search(q));});}});}
    String key(String s){try{byte[] b=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));StringBuilder out=new StringBuilder();for(byte x:b)out.append(String.format(Locale.ROOT,"%02x",x&255));return out.toString();}catch(Exception e){throw new IllegalStateException(e);}}
    File cache(String title){return new File(getFilesDir(),key(title)+".html");}
    Set<String> saved(){return new HashSet<>(prefs.getStringSet("saved",Collections.emptySet()));}
    void showSaved(){Set<String> set=saved();if(set.isEmpty())list.addView(text("Здесь появятся сохранённые страницы. Откройте книгу и нажмите «Сохранить».",16,MUTED));ArrayList<String> books=new ArrayList<>(set);Collections.sort(books);for(String s:books)row(s,"Доступно офлайн",()->open(s));}
    String source(String title){return "https://"+HOST+"/wiki/"+Uri.encode(title.replace(' ','_'),"/");}
    void open(String title){savePosition();if(reader!=null){reader.destroy();reader=null;}current=title;int id=++generation;base();
        LinearLayout bar=horizontal();bar.addView(button("‹ Назад",this::home));TextView head=text(title,17,INK);head.setMaxLines(2);head.setPadding(dp(10),0,0,0);bar.addView(head,new LinearLayout.LayoutParams(0,-2,1));root.addView(bar);gap(root,10);
        TextView status=text("Открываем страницу…",15,MUTED);root.addView(status);
        io.execute(()->{try{File f=cache(title);String body;if(f.exists()){try(InputStream in=new FileInputStream(f)){body=read(in);}}else{JSONObject data=request("action=parse&prop=text&disableeditsection=1&redirects=1&page="+enc(title));body=data.getJSONObject("parse").getString("text");}String content=body;runOnUiThread(()->{if(id==generation)display(title,content,status);});}catch(Exception e){runOnUiThread(()->{if(id==generation){status.setText("Страница недоступна. Проверьте интернет.");root.addView(button("Повторить",()->open(title)));}});}});
    }
    void display(String title,String body,TextView status){root.removeView(status);LinearLayout actions=horizontal();TextView save=button(saved().contains(title)?"Удалить":"Сохранить",()->{try{Set<String> s=saved();if(s.contains(title)){cache(title).delete();s.remove(title);Toast.makeText(this,"Удалено из офлайна",Toast.LENGTH_SHORT).show();}else{try(FileOutputStream out=new FileOutputStream(cache(title))){out.write(body.getBytes(StandardCharsets.UTF_8));}s.add(title);Toast.makeText(this,"Сохранено для чтения офлайн",Toast.LENGTH_SHORT).show();}prefs.edit().putStringSet("saved",s).apply();open(title);}catch(IOException e){Toast.makeText(this,"Не удалось сохранить",Toast.LENGTH_SHORT).show();}});actions.addView(save,new LinearLayout.LayoutParams(0,dp(46),1));actions.addView(button("A−",()->changeZoom(-10)));actions.addView(button("A+",()->changeZoom(10)));actions.addView(button("Источник",()->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(source(title))));}catch(Exception ignored){}}));root.addView(actions);gap(root,10);
        reader=new WebView(this);reader.setBackgroundColor(BG);reader.getSettings().setJavaScriptEnabled(false);reader.getSettings().setAllowFileAccess(false);reader.getSettings().setAllowContentAccess(false);reader.getSettings().setBlockNetworkLoads(true);reader.getSettings().setTextZoom(zoom);reader.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest req){Uri u=req.getUrl();if("https".equals(u.getScheme())&&HOST.equals(u.getHost())&&u.getPath()!=null&&u.getPath().startsWith("/wiki/")){String next=u.getPath().substring(6).replace('_',' ');if(next.equals(title)&&u.getFragment()!=null)return false;open(next);return true;}return true;}
            @Override public void onPageFinished(WebView v,String url){int y=prefs.getInt("pos_"+key(title),0);v.postDelayed(()->{if(reader==v&&current.equals(title))v.scrollTo(0,y);},300);}
        });root.addView(reader,new LinearLayout.LayoutParams(-1,0,1));
        String html="<!DOCTYPE html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><meta http-equiv='Content-Security-Policy' content=\"default-src 'none'; style-src 'unsafe-inline'; img-src data:;\"><style>body{background:#111816;color:#edf0e9;font:18px/1.7 serif;margin:0;padding:12px 4px 36px;overflow-wrap:anywhere}a{color:#bde5cc}p{margin:0 0 1.15em}table{max-width:100%;font-size:.9em}img{max-width:100%;height:auto}.mw-editsection,.noprint,.ws-noexport{display:none}h1,h2,h3{line-height:1.25}blockquote{margin:12px 15px}hr{border:0;border-top:1px solid #44564c}</style></head><body>"+body+"</body></html>";
        reader.loadDataWithBaseURL(source(title),html,"text/html","UTF-8",null);
    }
    void changeZoom(int delta){zoom=Math.max(80,Math.min(200,zoom+delta));prefs.edit().putInt("zoom",zoom).apply();if(reader!=null)reader.getSettings().setTextZoom(zoom);}
    void savePosition(){if(reader!=null&&!current.isEmpty())prefs.edit().putInt("pos_"+key(current),reader.getScrollY()).apply();}
    @Override protected void onPause(){savePosition();super.onPause();}
    @Override public void onBackPressed(){if(reader!=null||!current.isEmpty())home();else super.onBackPressed();}
    @Override protected void onDestroy(){savePosition();if(reader!=null)reader.destroy();io.shutdownNow();super.onDestroy();}
}
