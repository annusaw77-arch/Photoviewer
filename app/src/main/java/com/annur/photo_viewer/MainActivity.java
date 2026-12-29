package com.annur.photo_viewer;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.UUID;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private final String BASE=BuildConfig.SUPABASE_URL, KEY=BuildConfig.SUPABASE_KEY;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private String token="",userId="",email="",username="";
    private LinearLayout root,content;
    private EditText emailInput,passInput,userInput;
    private static final int PICK=41;
    private final int bg=Color.rgb(13,15,19),panel=Color.rgb(25,28,34),white=Color.WHITE,muted=Color.rgb(165,170,180),accent=Color.rgb(170,255,70);

    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        android.content.SharedPreferences p=getSharedPreferences("social",0);token=p.getString("token","");userId=p.getString("uid","");email=p.getString("email","");username=p.getString("username","");
        if(token.isEmpty())showAuth();else showShell("Home");
    }
    private void base(String title){root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(bg);root.setPadding(dp(16),dp(12),dp(16),dp(8));
        root.addView(txt(title,25,white,true),new LinearLayout.LayoutParams(-1,dp(48)));content=new LinearLayout(this);content.setOrientation(1);
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.addView(content);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);}
    private void showAuth(){base("PhotoSocial");add(content,"Share moments. Connect with people.",14,muted,false);space(content,20);add(content,"Create account or sign in",19,white,true);
        userInput=edit("Username (new accounts)");content.addView(userInput,lp(54,10));emailInput=edit("Email address");emailInput.setInputType( android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);content.addView(emailInput,lp(54,10));
        passInput=edit("Password (6+ characters)");passInput.setInputType( android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);content.addView(passInput,lp(54,16));
        Button s=btn("Create account");content.addView(s,lp(52,8));s.setOnClickListener(v->auth(true));Button l=btn("Sign in");content.addView(l,lp(52,8));l.setOnClickListener(v->auth(false));
        add(content,"If email confirmation is enabled, confirm your email before signing in.",12,muted,false);}
    private void auth(boolean create){String em=emailInput.getText().toString().trim(),pw=passInput.getText().toString(),un=userInput.getText().toString().trim();
        if(em.isEmpty()||pw.length()<6||(create&&un.length()<3)){toast("Enter a valid email, password and username (3+ characters).");return;}toast("Connecting…");
        io.execute(()->{try{JSONObject body=new JSONObject().put("email",em).put("password",pw);if(create)body.put("data",new JSONObject().put("username",un).put("full_name",un));
            JSONObject res=call("POST",create?"/auth/v1/signup":"/auth/v1/token?grant_type=password",body,null);JSONObject u=res.optJSONObject("user");String at=res.optString("access_token","");
            if(at.isEmpty()||u==null){runOnUiThread(()->toast("Account created. Check email confirmation, then sign in."));return;}
            token=at;userId=u.optString("id");email=em;JSONObject meta=u.optJSONObject("user_metadata");username=meta==null?un:meta.optString("username",un);
            getSharedPreferences("social",0).edit().putString("token",token).putString("uid",userId).putString("email",email).putString("username",username).apply();runOnUiThread(()->showShell("Home"));
        }catch(Exception e){runOnUiThread(()->toast(err(e)));}});}
    private void showShell(String page){base("PhotoSocial");LinearLayout nav=new LinearLayout(this);String[] tabs={"Home","Search","Upload","Alerts","Profile"};
        for(String x:tabs){Button b=btn(x);b.setTextSize(12);nav.addView(b,new LinearLayout.LayoutParams(0,dp(46),1));b.setOnClickListener(v->{if(x.equals("Upload"))pick();else showShell(x);});}
        root.addView(nav,new LinearLayout.LayoutParams(-1,dp(48)));switch(page){case "Search":search();break;case "Alerts":alerts();break;case "Profile":profile();break;default:feed();}}
    private void feed(){add(content,"Your feed",20,white,true);add(content,"Photos and videos from the community",12,muted,false);io.execute(()->{try{JSONArray a=new JSONArray(raw("GET","/rest/v1/posts?select=*,profiles(username),likes(count),comments(count)&order=created_at.desc&limit=40",null));runOnUiThread(()->render(a));}catch(Exception e){runOnUiThread(()->add(content,"Feed error: "+err(e),13,muted,false));}});}
    private void render(JSONArray a){if(a.length()==0){add(content,"No posts yet. Upload the first photo.",15,muted,false);return;}
        for(int i=0;i<a.length();i++){JSONObject p=a.optJSONObject(i);if(p==null)continue;JSONObject prof=p.optJSONObject("profiles");String owner=prof==null?"user":prof.optString("username","user"),id=p.optString("id"),uid=p.optString("user_id"),path=p.optString("media_path"),type=p.optString("media_type");
            LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(10),dp(10),dp(10),dp(10));card.setBackgroundColor(panel);content.addView(card,lp(-2,12));add(card,"@"+owner,15,accent,true);
            String url=BASE+"/storage/v1/object/public/post-media/"+path;
            if(type.equals("image")){ImageView im=new ImageView(this);im.setAdjustViewBounds(true);im.setScaleType(ImageView.ScaleType.CENTER_CROP);card.addView(im,new LinearLayout.LayoutParams(-1,dp(260)));load(url,im);}
            else{Button video=btn("Open video");card.addView(video);video.setOnClickListener(v->{try{Intent it=new Intent(Intent.ACTION_VIEW,Uri.parse(url));it.setDataAndType(Uri.parse(url),"video/*");startActivity(it);}catch(Exception e){toast("No video player available.");}});}
            String caption=p.optString("caption");if(!caption.isEmpty())add(card,caption,14,white,false);
            JSONArray likes=p.optJSONArray("likes"),comments=p.optJSONArray("comments");int lc=likes!=null&&likes.length()>0?likes.optJSONObject(0).optInt("count"):0;int cc=comments!=null&&comments.length()>0?comments.optJSONObject(0).optInt("count"):0;
            LinearLayout actions=new LinearLayout(this);card.addView(actions);Button like=btn("Like ("+lc+")");actions.addView(like,new LinearLayout.LayoutParams(0,dp(44),1));like.setOnClickListener(v->like(id,like));
            Button cm=btn("Comment ("+cc+")");actions.addView(cm,new LinearLayout.LayoutParams(0,dp(44),1));cm.setOnClickListener(v->comment(id));
            if(uid.equals(userId)){Button del=btn("Delete");actions.addView(del);del.setOnClickListener(v->delete(id));}else{Button f=btn("Follow");actions.addView(f);f.setOnClickListener(v->follow(uid));}
        }}
    private void search(){add(content,"Find people",20,white,true);EditText q=edit("Search username");content.addView(q,lp(52,8));Button go=btn("Search");content.addView(go,lp(48,8));LinearLayout results=new LinearLayout(this);results.setOrientation(1);content.addView(results);
        go.setOnClickListener(v->{String term=q.getText().toString().trim();if(term.isEmpty())return;results.removeAllViews();io.execute(()->{try{String enc=URLEncoder.encode(term,"UTF-8");JSONArray a=new JSONArray(raw("GET","/rest/v1/profiles?select=id,username,full_name&username=ilike.*"+enc+"*&limit=30",null));runOnUiThread(()->{for(int i=0;i<a.length();i++){JSONObject u=a.optJSONObject(i);String id=u.optString("id");LinearLayout row=new LinearLayout(this);results.addView(row);row.addView(txt("@"+u.optString("username")+"  "+u.optString("full_name"),15,white,true),new LinearLayout.LayoutParams(0,dp(48),1));if(!id.equals(userId)){Button f=btn("Follow");row.addView(f);f.setOnClickListener(x->follow(id));}}});}catch(Exception e){runOnUiThread(()->toast(err(e)));}});});}
    private void profile(){add(content,"Your profile",20,white,true);add(content,"@"+username,16,accent,true);add(content,email,13,muted,false);
        EditText name=edit("Display name");content.addView(name,lp(50,8));EditText bio=edit("Bio (160 characters)");content.addView(bio,lp(50,8));Button save=btn("Save profile");content.addView(save,lp(48,8));
        save.setOnClickListener(v->io.execute(()->{try{call("PATCH","/rest/v1/profiles?id=eq."+userId,new JSONObject().put("full_name",name.getText().toString()).put("bio",bio.getText().toString()),token);runOnUiThread(()->toast("Profile updated"));}catch(Exception e){runOnUiThread(()->toast(err(e)));}}));
        io.execute(()->{try{JSONArray a=new JSONArray(raw("GET","/rest/v1/posts?select=id&user_id=eq."+userId,null));runOnUiThread(()->add(content,"Posts: "+a.length(),14,muted,false));}catch(Exception ignored){}});
        Button out=btn("Sign out");content.addView(out,lp(48,20));out.setOnClickListener(v->{getSharedPreferences("social",0).edit().clear().apply();token="";userId="";showAuth();});}
    private void alerts(){add(content,"Notifications",20,white,true);io.execute(()->{try{JSONArray a=new JSONArray(raw("GET","/rest/v1/notifications?select=*&order=created_at.desc&limit=50",null));runOnUiThread(()->{if(a.length()==0)add(content,"No notifications yet.",14,muted,false);for(int i=0;i<a.length();i++){JSONObject n=a.optJSONObject(i);add(content,n.optString("kind")+" • "+n.optString("created_at"),14,white,false);}});}catch(Exception e){runOnUiThread(()->add(content,err(e),13,muted,false));}});}
    private void like(String id,Button b){io.execute(()->{try{JSONArray a=new JSONArray(raw("GET","/rest/v1/likes?select=post_id&post_id=eq."+id+"&user_id=eq."+userId,null));if(a.length()>0)raw("DELETE","/rest/v1/likes?post_id=eq."+id+"&user_id=eq."+userId,null);else call("POST","/rest/v1/likes",new JSONObject().put("post_id",id).put("user_id",userId),token);runOnUiThread(()->b.setText(a.length()>0?"Like":"Liked"));}catch(Exception e){runOnUiThread(()->toast(err(e)));}});}
    private void comment(String id){EditText in=new EditText(this);in.setHint("Write a comment");new AlertDialog.Builder(this).setTitle("Comment").setView(in).setNegativeButton("Cancel",null).setPositiveButton("Post",(d,w)->io.execute(()->{try{call("POST","/rest/v1/comments",new JSONObject().put("post_id",id).put("user_id",userId).put("body",in.getText().toString().trim()),token);runOnUiThread(()->toast("Comment posted"));}catch(Exception e){runOnUiThread(()->toast(err(e)));}})).show();}
    private void follow(String id){io.execute(()->{try{call("POST","/rest/v1/follows",new JSONObject().put("follower_id",userId).put("following_id",id),token);runOnUiThread(()->toast("Followed"));}catch(Exception e){runOnUiThread(()->toast(err(e)));}});}
    private void delete(String id){new AlertDialog.Builder(this).setMessage("Delete this post?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->io.execute(()->{try{raw("DELETE","/rest/v1/posts?id=eq."+id,null);runOnUiThread(()->showShell("Home"));}catch(Exception e){runOnUiThread(()->toast(err(e)));}})).show();}
    private void pick(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/jpeg","image/png","image/webp","video/mp4","video/quicktime"});startActivityForResult(i,PICK);}
    @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r==PICK&&c==RESULT_OK&&d!=null&&d.getData()!=null){Uri u=d.getData();io.execute(()->upload(u));}}
    private void upload(Uri uri){try{String mime=getContentResolver().getType(uri);if(mime==null||(!mime.startsWith("image/")&&!mime.startsWith("video/")))throw new Exception("Unsupported media type");boolean video=mime.startsWith("video/");String path=userId+"/"+UUID.randomUUID()+(video?".mp4":".jpg");
        InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))>0)out.write(b,0,n);in.close();byte[] data=out.toByteArray();if(data.length>(video?50:10)*1024*1024)throw new Exception("Media file is too large.");
        uploadBytes("/storage/v1/object/post-media/"+path,data,mime);call("POST","/rest/v1/posts",new JSONObject().put("user_id",userId).put("caption","").put("media_path",path).put("media_type",video?"video":"image"),token);runOnUiThread(()->{toast("Post uploaded");showShell("Home");});
        }catch(Exception e){runOnUiThread(()->toast(err(e)));}}
    private JSONObject call(String method,String path,JSONObject body,String auth)throws Exception{String s=raw(method,path,body==null?null:body.toString(),auth);return s.isEmpty()?new JSONObject():new JSONObject(s);}
    private JSONObject call(String method,String path,JSONObject body)throws Exception{return call(method,path,body,token);}
    private String raw(String method,String path,String body)throws Exception{return raw(method,path,body,token);}
    private String raw(String method,String path,JSONObject body)throws Exception{return raw(method,path,body==null?null:body.toString(),token);}
    private String raw(String method,String path,String body,String auth)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(BASE+path).openConnection();c.setRequestMethod(method);c.setConnectTimeout(20000);c.setReadTimeout(20000);c.setRequestProperty("apikey",KEY);c.setRequestProperty("Authorization","Bearer "+(auth==null||auth.isEmpty()?KEY:auth));c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Prefer","return=representation");
        if(body!=null){c.setDoOutput(true);c.getOutputStream().write(body.getBytes("UTF-8"));}int code=c.getResponseCode();String res=read(code>=200&&code<300?c.getInputStream():c.getErrorStream());c.disconnect();if(code<200||code>=300)throw new Exception(res.isEmpty()?"HTTP "+code:res);return res;}
    private void uploadBytes(String path,byte[] bytes,String mime)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(BASE+path).openConnection();c.setRequestMethod("POST");c.setDoOutput(true);c.setConnectTimeout(30000);c.setReadTimeout(30000);c.setRequestProperty("apikey",KEY);c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Content-Type",mime);c.getOutputStream().write(bytes);int code=c.getResponseCode();String s=read(code>=200&&code<300?c.getInputStream():c.getErrorStream());c.disconnect();if(code<200||code>=300)throw new Exception(s);}
    private String read(InputStream in)throws Exception{if(in==null)return "";ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[4096];int n;while((n=in.read(b))>0)o.write(b,0,n);in.close();return o.toString("UTF-8");}
    private void load(String url,ImageView v){io.execute(()->{try{HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();android.graphics.Bitmap bm=android.graphics.BitmapFactory.decodeStream(c.getInputStream());c.disconnect();runOnUiThread(()->v.setImageBitmap(bm));}catch(Exception ignored){}});}
    private String err(Exception e){String s=e.getMessage();try{JSONObject j=new JSONObject(s);return j.optString("msg",j.optString("message",s));}catch(Exception ignored){}return s==null?"Request failed":s;}
    private EditText edit(String h){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(h);e.setHintTextColor(muted);e.setTextColor(white);e.setPadding(dp(12),0,dp(12),0);e.setBackgroundColor(panel);return e;}
    private Button btn(String s){Button b=new Button(this);b.setText(s);b.setTextColor(white);b.setAllCaps(false);return b;}
    private TextView txt(String s,int z,int c,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(z);t.setTextColor(c);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private void add(LinearLayout p,String s,int z,int c,boolean bold){TextView t=txt(s,z,c,bold);t.setPadding(0,dp(6),0,dp(6));p.addView(t);}
    private LinearLayout.LayoutParams lp(int h,int bottom){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,h<0?h:dp(h));p.bottomMargin=dp(bottom);return p;}
    private void space(LinearLayout p,int h){p.addView(new View(this),new LinearLayout.LayoutParams(1,dp(h)));}
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
}
