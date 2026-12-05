package com.purrfolio.mco1;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.PasswordTransformationMethod;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.zxing.WriterException;
import com.purrfolio.mco1.databinding.ScreenPhaseTwoBinding;
import com.purrfolio.mco1.databinding.PhaseTwoInfoRowBinding;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.json.JSONObject;

/** Native secondary screens and forms. */
public class PhaseTwoScreens {
    public static final Set<String> destinations=new HashSet<>(Arrays.asList(
            "Create Account","Log In","Reset Password","Profile","Personal Information",
            "Account Settings","Notifications","Add Your Pet","Edit Pet Profile","Pets","Care Circle",
            "Voice Log","Sound Journal","Records","Paperless Inbox","Vaccination Card","Browse Records",
            "Reminders","Calendar","Pet ID QR","Emergency","Offline & Sync","Care Circle Access",
            "Activity Log","QR Privacy","Scan Pet ID","More"));
    private static final Set<String> CARE_KINDS=new HashSet<>(Arrays.asList("Feeding","Medication","Water",
            "Playtime","Vet Visit","Grooming","Home","Pets","Care","Notes","More","Plus","Back",
            "Close","Arrow","Chevron","Check","Energy","Food","Mood","Mic","Wave","Link","Eye","EyeOff",
            "Share","QR","Microchip","Edit","Heart","Weight","Emergency"));
    protected final Activity a;
    protected final JSONObject pet;
    protected final List<JSONObject> pets,logs,reminders;
    protected final Consumer<String> go;
    protected final Runnable choose,recognizeVoice,toggleSoundRecording,addReminder,goBack;
    protected final AccountActions account;
    protected final Consumer<Integer> selectPet;
    protected final BiConsumer<Map<String,String>,Boolean> savePet;
    protected final BiConsumer<String,String> saveLog;
    protected final Consumer<String> captureVoice;
    protected final Supplier<List<JSONObject>> soundRows;
    protected final Consumer<JSONObject> playRecording,toggleReminder;
    protected final Consumer<Boolean> onPetPhoto;
    protected final String pendingPetPhotoUri;
    protected final SharedPreferences prefs;
    protected final boolean night;
    protected final int bg,surface,elevated,primary,lavender,ink,sub,outline,pink,mint,coral,yellow,blue;
    protected LinearLayout body;
    protected String activeScreen="";

    public PhaseTwoScreens(Activity a,JSONObject pet,List<JSONObject> pets,List<JSONObject> logs,
            List<JSONObject> reminders,Consumer<String> go,Runnable choose,
            Consumer<Integer> selectPet,BiConsumer<Map<String,String>,Boolean> savePet,
            BiConsumer<String,String> saveLog,Runnable recognizeVoice,
            Consumer<String> captureVoice,Runnable toggleSoundRecording,
            Supplier<List<JSONObject>> soundRows,Consumer<JSONObject> playRecording,
            Runnable addReminder,Consumer<JSONObject> toggleReminder,AccountActions account,
            Runnable goBack,String pendingPetPhotoUri,Consumer<Boolean> onPetPhoto){
        this.a=a;this.pet=pet;this.pets=pets;this.logs=logs;this.reminders=reminders;
        this.go=go;this.choose=choose;this.selectPet=selectPet;this.savePet=savePet;this.saveLog=saveLog;
        this.recognizeVoice=recognizeVoice;this.captureVoice=captureVoice;
        this.toggleSoundRecording=toggleSoundRecording;this.soundRows=soundRows;
        this.playRecording=playRecording;this.addReminder=addReminder;this.toggleReminder=toggleReminder;
        this.account=account;this.goBack=goBack;this.pendingPetPhotoUri=pendingPetPhotoUri;this.onPetPhoto=onPetPhoto;
        prefs=a.getSharedPreferences("purrfolio_demo",Activity.MODE_PRIVATE);
        night=(a.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        bg=color(night?"#101014":"#FCF9FF");surface=color(night?"#1C1B26":"#F3EDF8");
        elevated=color(night?"#24222F":"#EDE2F5");primary=color(night?"#D8B4F8":"#8051A8");
        lavender=color("#D8B4F8");ink=color(night?"#F8F2FF":"#292130");
        sub=color(night?"#BDB3CD":"#72647D");outline=color(night?"#373243":"#DED1E8");
        pink=color("#F3B6D7");mint=color("#91E5C8");coral=color(night?"#FF8298":"#B32646");
        yellow=color("#FFD18C");blue=color("#9BCBFF");
    }
    protected String name(){return pet.optString("name","Mochi");}
    protected int color(String hex){return Color.parseColor(hex);}
    protected int dp(int value){return (int)(value*a.getResources().getDisplayMetrics().density+.5f);}
    protected LinearLayout col(){LinearLayout v=new LinearLayout(a);v.setOrientation(LinearLayout.VERTICAL);return v;}
    protected LinearLayout row(){LinearLayout v=new LinearLayout(a);v.setOrientation(LinearLayout.HORIZONTAL);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    protected void pad(View v,int l,int t,int r,int b){v.setPadding(dp(l),dp(t),dp(r),dp(b));}
    protected void pad(View v,int l,int t){pad(v,l,t,l,t);}
    protected GradientDrawable shape(int c,int r,boolean border){GradientDrawable d=new GradientDrawable();
        d.setColor(c);d.setCornerRadius(dp(r));if(border)d.setStroke(dp(1),outline);return d;}
    protected GradientDrawable shape(int c,int r){return shape(c,r,true);}
    protected GradientDrawable shape(){return shape(surface,20,true);}
    protected TextView text(String value,float size,int color,int weight,boolean display){TextView t=new TextView(a);
        t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);
        BrandType.apply(t,display,weight);t.setLineSpacing(dp(2),1f);return t;}
    protected TextView text(String value,float size,int color,int weight){return text(value,size,color,weight,false);}
    protected TextView text(String value,float size,int color){return text(value,size,color,400,false);}
    protected TextView heading(String value,float size){return text(value,size,primary,600,true);}
    protected TextView heading(String value){return heading(value,30);}
    protected TextView section(String value){return text(value,19,primary,600,true);}
    protected View icon(String kind,int size,int tint){View view=CARE_KINDS.contains(kind)?
            new CareArtwork(a,kind,tint):new DetailIcon(a,kind,tint);
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(size),dp(size)));
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return view;}
    protected View icon(String kind,int size){return icon(kind,size,primary);}
    protected void add(View v,int height,int gap){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,height<0?height:dp(height));p.bottomMargin=dp(gap);body.addView(v,p);}
    protected void add(View v,int height){add(v,height,0);}
    protected void add(View v){add(v,-2,0);}
    protected void gap(int height){add(new View(a),height);}
    protected void push(int minimum){body.addView(new View(a),new LinearLayout.LayoutParams(1,dp(minimum),1));}
    protected LinearLayout steps(int count){LinearLayout r=row();r.setGravity(Gravity.CENTER);
        for(int i=0;i<count;i++){if(i>0){View divider=new View(a);divider.setBackgroundColor(outline);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(22),dp(2));p.setMargins(dp(4),0,dp(4),0);r.addView(divider,p);}
            View dot=new View(a);dot.setBackground(shape(i==0?lavender:bg,12,true));
            r.addView(dot,new LinearLayout.LayoutParams(dp(i==0?16:12),dp(i==0?16:12)));}
        r.setContentDescription("Step 1 of "+count);return r;}
    protected TextView center(String value,float size,int color,int weight){TextView t=text(value,size,color,weight);t.setGravity(Gravity.CENTER);return t;}
    protected TextView center(String value){return center(value,14,sub,400);}
    protected FrameLayout action(String kind,String label,Runnable callback){FrameLayout frame=new FrameLayout(a);
        frame.setContentDescription(label);frame.setFocusable(true);frame.setOnClickListener(v->callback.run());
        int tint=kind.equals("Check")||kind.equals("Camera")?color("#201528"):kind.equals("Warning")||kind.equals("Lock")?coral:primary;
        frame.addView(icon(kind,26,tint),new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER));
        frame.setMinimumWidth(dp(48));frame.setMinimumHeight(dp(48));return frame;}
    protected TextView button(String label,boolean secondary,int tint,Runnable callback){TextView t=text(label,15,secondary?primary:color("#201528"),700);
        t.setGravity(Gravity.CENTER);t.setMinHeight(dp(52));t.setBackground(shape(secondary?elevated:tint,30,secondary));
        t.setFocusable(true);t.setOnClickListener(v->callback.run());return t;}
    protected TextView button(String label,Runnable callback){return button(label,false,lavender,callback);}
    protected TextView button(String label,boolean secondary,Runnable callback){return button(label,secondary,lavender,callback);}
    protected void preview(String message){new AlertDialog.Builder(a).setTitle("Frontend preview").setMessage(message).setPositiveButton("OK",null).show();}
    protected void notice(String message){Toast.makeText(a,message,Toast.LENGTH_LONG).show();}
    protected void demoLabel(String label){TextView t=text(label,11,sub,500);t.setGravity(Gravity.END);add(t,18,3);}
    protected void demoLabel(){demoLabel("Sample content");}
    protected void header(String title,String subtitle,String back,String extra,Runnable onExtra,float size,boolean left){
        FrameLayout panel=new FrameLayout(a);int height=title.length()>23?92:68;
        if(!left)panel.addView(action("Back","Back",()->goBack.run()),new FrameLayout.LayoutParams(dp(40),dp(40),Gravity.TOP|Gravity.START));
        TextView heading=heading(title,size);if(title.equals("Emergency Mode"))heading.setTextColor(coral);
        heading.setGravity(left?Gravity.START|Gravity.CENTER_VERTICAL:Gravity.CENTER);heading.setMaxLines(2);
        FrameLayout.LayoutParams hp=new FrameLayout.LayoutParams(-1,dp(height-16));hp.topMargin=dp(16);if(left)hp.rightMargin=dp(50);panel.addView(heading,hp);
        if(extra!=null)panel.addView(action(extra,extra.equals("Plus")?"Add":extra,onExtra==null?()->{}:onExtra),
                new FrameLayout.LayoutParams(dp(44),dp(44),Gravity.TOP|Gravity.END));
        add(panel,height,subtitle==null?10:0);if(subtitle!=null)add(center(subtitle),-2,18);
    }
    protected void header(String title,String subtitle,String back){header(title,subtitle,back,null,null,30,false);}
    protected void header(String title){header(title,null,"More",null,null,30,false);}
    protected ImageView art(int resource,int height){ImageView view=new ImageView(a);
        view.setImageResource(resource);view.setScaleType(ImageView.ScaleType.FIT_CENTER);view.setAdjustViewBounds(true);
        view.setContentDescription("PURRFOLIO illustration from the supplied wireframe");
        view.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(height)));return view;}
    protected FrameLayout portrait(int resource,int size,int ring){FrameLayout frame=new FrameLayout(a);
        frame.setBackground(shape(ring,size,false));pad(frame,3,3);
        ImageView image=new ImageView(a);image.setImageResource(resource);image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackground(shape(surface,size,false));image.setClipToOutline(true);image.setContentDescription("Pet portrait");
        frame.addView(image,new FrameLayout.LayoutParams(-1,-1));frame.setLayoutParams(new LinearLayout.LayoutParams(dp(size),dp(size)));return frame;}
    protected FrameLayout portrait(int resource,int size){return portrait(resource,size,primary);}
    protected FrameLayout portrait(int size){return portrait(R.drawable.pdf_mochi,size,primary);}
    protected View portraitHero(int size,boolean decorated,boolean editable){FrameLayout frame=new FrameLayout(a);
        FrameLayout image=portrait(size);
        // Editable heroes are the user's own profile photo; the others keep the brand artwork.
        String photo=editable?prefs.getString("profile:photo",null):null;
        android.graphics.Bitmap bitmap=photo==null?null:UserRepository.decodePhoto(photo);
        if(bitmap!=null){ImageView view=(ImageView)image.getChildAt(0);view.setImageBitmap(bitmap);view.setContentDescription("Your profile photo");}
        frame.addView(image,new FrameLayout.LayoutParams(dp(size),dp(size),Gravity.CENTER));
        if(editable){FrameLayout camera=action("Camera","Change photo",()->account.changeProfilePhoto());
            camera.setBackground(shape(lavender,30,false));camera.setTranslationX(dp((size-35)/2));camera.setTranslationY(dp((size-30)/2));
            frame.addView(camera,new FrameLayout.LayoutParams(dp(44),dp(44),Gravity.CENTER));}
        if(decorated){View heart=icon("Heart",26,pink);heart.setTranslationX(-dp((size+65)/2));heart.setTranslationY(-dp(15));
            frame.addView(heart,new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER));
            View sparkle=icon("Sparkle",24);sparkle.setTranslationX(dp((size+65)/2));sparkle.setTranslationY(dp(20));
            frame.addView(sparkle,new FrameLayout.LayoutParams(dp(24),dp(24),Gravity.CENTER));}
        return frame;
    }
    protected View petPhotoEditor(String uri,int size,Runnable manage){FrameLayout frame=new FrameLayout(a);FrameLayout image=portrait(size);
        if(uri!=null&&!uri.isEmpty())try{((ImageView)image.getChildAt(0)).setImageURI(Uri.parse(uri));}catch(Exception ignored){}
        frame.addView(image,new FrameLayout.LayoutParams(dp(size),dp(size),Gravity.CENTER));
        FrameLayout camera=action("Camera",uri==null||uri.isEmpty()?"Add pet photo":"Manage pet photo",manage);
        camera.setBackground(shape(lavender,30,false));camera.setTranslationX(dp((size-35)/2));camera.setTranslationY(dp((size-30)/2));
        frame.addView(camera,new FrameLayout.LayoutParams(dp(44),dp(44),Gravity.CENTER));
        frame.setContentDescription(uri==null||uri.isEmpty()?"Pet portrait. Add a photo from this device.":
                "Saved pet photo. Tap to change or remove it.");return frame;}
    protected EditText field(String label,String value,String kind,String hint,boolean password,boolean multiline,
            List<String> dropdown,LinearLayout parent){
        LinearLayout box=row();box.setBackground(shape());pad(box,15,10);
        LinearLayout.LayoutParams iconParams=new LinearLayout.LayoutParams(dp(30),dp(32));iconParams.rightMargin=dp(14);
        box.addView(icon(kind,26),iconParams);
        LinearLayout labels=col();labels.addView(text(label,12,sub));
        EditText entry=new EditText(a);entry.setText(value);entry.setHint(hint);entry.setTextSize(15);entry.setTextColor(ink);
        entry.setHintTextColor(sub);BrandType.apply(entry,false,500);entry.setBackground(null);entry.setPadding(0,dp(3),0,0);
        entry.setIncludeFontPadding(false);entry.setSingleLine(!multiline);entry.setContentDescription(label);
        int inputType=password?InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD:
                label.contains("Email")?InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS:
                label.contains("Phone")?InputType.TYPE_CLASS_PHONE:
                label.equals("Weight")?InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL:
                multiline?InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE:
                InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
        entry.setInputType(inputType);
        if(multiline){entry.setMinLines(2);entry.setGravity(Gravity.TOP);}
        labels.addView(entry,new LinearLayout.LayoutParams(-1,-2));box.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        if(password){entry.setTransformationMethod(PasswordTransformationMethod.getInstance());
            // Crossed-out eye while the password is hidden, open eye while it is shown.
            FrameLayout[] toggle=new FrameLayout[1];
            toggle[0]=action("EyeOff","Show password",()->{int start=entry.getSelectionStart();
                boolean show=entry.getTransformationMethod()!=null;
                entry.setTransformationMethod(show?null:PasswordTransformationMethod.getInstance());
                entry.setSelection(Math.max(start,0));
                ((CareArtwork)toggle[0].getChildAt(0)).setArtwork(show?"Eye":"EyeOff",primary);
                toggle[0].setContentDescription(show?"Hide password":"Show password");
                toggle[0].announceForAccessibility(show?"Password shown":"Password hidden");});
            box.addView(toggle[0],new LinearLayout.LayoutParams(dp(40),dp(40)));}
        if(dropdown!=null){entry.setFocusable(false);Runnable pick=()->new AlertDialog.Builder(a).setTitle(label)
                .setItems(dropdown.toArray(new String[0]),(dialog,index)->entry.setText(dropdown.get(index))).show();
            box.setOnClickListener(v->pick.run());entry.setOnClickListener(v->pick.run());
            box.addView(action("Down","Choose "+label,pick),new LinearLayout.LayoutParams(dp(34),dp(40)));}
        if(label.contains("Birthday")||label.equals("Date of Birth")){entry.setFocusable(false);
            Runnable pick=()->{Calendar now=Calendar.getInstance();new DatePickerDialog(a,(view,year,month,day)->
                    entry.setText(String.format(Locale.US,"%04d-%02d-%02d",year,month+1,day)),
                    now.get(Calendar.YEAR),now.get(Calendar.MONTH),now.get(Calendar.DAY_OF_MONTH)).show();};
            entry.setOnClickListener(v->pick.run());box.setOnClickListener(v->pick.run());box.addView(icon("Down",22));}
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(multiline?102:70));params.bottomMargin=dp(8);
        (parent==null?body:parent).addView(box,params);return entry;
    }
    protected EditText field(String label,String value,String kind){return field(label,value,kind,"",false,false,null,null);}
    protected EditText field(String label,String value){return field(label,value,"Person","",false,false,null,null);}
    protected View infoRow(String kind,String label,String detail,String trailing,int tint,Runnable callback){
        PhaseTwoInfoRowBinding binding=PhaseTwoInfoRowBinding.inflate(a.getLayoutInflater());
        LinearLayout r=binding.infoRowRoot;r.setBackground(shape());pad(r,15,10);
        r.setFocusable(true);r.setOnClickListener(v->callback.run());
        binding.iconHost.addView(icon(kind,27,tint),new FrameLayout.LayoutParams(dp(27),dp(27),Gravity.CENTER));
        binding.title.setText(label);binding.title.setTextColor(tint==coral?coral:ink);
        BrandType.apply(binding.title,false,700);binding.title.setLineSpacing(dp(2),1f);
        if(detail!=null){binding.detail.setVisibility(View.VISIBLE);binding.detail.setText(detail);
            binding.detail.setTextColor(sub);BrandType.apply(binding.detail,false,400);
            binding.detail.setLineSpacing(dp(2),1f);}
        if(trailing!=null&&!trailing.isEmpty())binding.trailingHost.addView(icon(trailing,23),
                new FrameLayout.LayoutParams(dp(23),dp(23),Gravity.CENTER));
        else binding.trailingHost.setVisibility(View.GONE);
        return r;
    }
    protected View infoRow(String kind,String label,Runnable callback){return infoRow(kind,label,null,"Chevron",primary,callback);}
    protected View infoRow(String kind,String label,String detail,Runnable callback){return infoRow(kind,label,detail,"Chevron",primary,callback);}
    protected View toggleRow(String kind,String label,String description,boolean defaultValue,String key,boolean persist){
        return toggleRow(kind,label,description,defaultValue,key,persist,null);}
    protected View toggleRow(String kind,String label,String description,boolean defaultValue,String key,boolean persist,Consumer<Boolean> onChange){
        LinearLayout r=row();r.setBackground(shape());pad(r,14,8);
        LinearLayout.LayoutParams iconParams=new LinearLayout.LayoutParams(dp(30),dp(32));iconParams.rightMargin=dp(12);r.addView(icon(kind,27),iconParams);
        LinearLayout labels=col();labels.addView(text(label,14,ink,700));
        if(description!=null){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(5);labels.addView(text(description,11,sub),p);}
        r.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        Switch toggle=new Switch(a);toggle.setContentDescription(label);toggle.setChecked(prefs.getBoolean(key,defaultValue));
        toggle.setShowText(false);toggle.setSplitTrack(false);toggle.setSwitchMinWidth(dp(46));
        GradientDrawable thumb=shape(Color.WHITE,20,false);thumb.setSize(dp(24),dp(24));toggle.setThumbDrawable(thumb);
        GradientDrawable track=shape(lavender,20,false);track.setSize(dp(46),dp(27));toggle.setTrackDrawable(track);
        toggle.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        toggle.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{lavender,outline}));
        toggle.setOnCheckedChangeListener((button,checked)->{if(persist)prefs.edit().putBoolean(key,checked).apply();
            if(onChange!=null)onChange.accept(checked);});
        r.addView(toggle,new LinearLayout.LayoutParams(dp(50),dp(44)));return r;
    }
    protected View toggleRow(String kind,String label,String description){return toggleRow(kind,label,description,true,"setting:"+label,true);}
    protected void sectionLabel(String label,int gap){add(section(label),-2,gap);}
    protected void sectionLabel(String label){sectionLabel(label,12);}
    protected View chips(List<String> labels,String selected,java.util.function.Consumer<String> onSelect){LinearLayout r=row();
        for(String label:labels){TextView chip=text(label,12,label.equals(selected)?color("#24192E"):ink,700);
            chip.setGravity(Gravity.CENTER);chip.setBackground(shape(label.equals(selected)?lavender:surface,24,true));pad(chip,10,9);
            chip.setFocusable(true);chip.setOnClickListener(v->onSelect.accept(label));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(38),1);p.setMargins(dp(2),0,dp(2),0);r.addView(chip,p);}
        return r;
    }
    protected View chips(List<String> labels,java.util.function.Consumer<String> onSelect){return chips(labels,labels.get(0),onSelect);}
    protected void createAccount(){
        LinearLayout top=row();top.addView(action("Back","Back",()->goBack.run()),new LinearLayout.LayoutParams(dp(44),dp(44)));
        top.addView(steps(3),new LinearLayout.LayoutParams(0,dp(44),1));top.addView(new View(a),new LinearLayout.LayoutParams(dp(44),1));add(top,48,12);
        TextView title=heading("Create Account",32);title.setGravity(Gravity.CENTER);add(title,48,4);
        add(center("Let's get to know you!",17,ink,600),28,24);
        EditText fullName=field("Full Name","","Person","Juan dela Cruz",false,false,null,null);
        EditText email=field("Email Address","","Mail","youremail@dlsu.edu.ph",false,false,null,null);
        EditText password=field("Password","","Lock","",true,false,null,null);
        LinearLayout requirements=col();requirements.setBackground(shape());pad(requirements,18,12);
        String[] checks={"At least 8 characters","1 letter and 1 number","1 special character"};
        List<LinearLayout> rows=new ArrayList<>();
        for(String label:checks){LinearLayout r=row();LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(26),dp(26));ip.rightMargin=dp(12);
            r.addView(icon("Check",22),ip);r.addView(text(label,14,sub));requirements.addView(r,new LinearLayout.LayoutParams(-1,dp(32)));rows.add(r);}
        password.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void afterTextChanged(Editable value){}
            public void onTextChanged(CharSequence value,int start,int before,int count){
                List<Boolean> ok=Validators.passwordRules(value.toString());for(int i=0;i<3;i++)rows.get(i).setAlpha(ok.get(i)?1f:.45f);}});
        add(requirements,124,20);
        add(button("Continue",()->{
            fullName.setError(Validators.fullName(fullName.getText().toString()));
            email.setError(Validators.email(email.getText().toString()));
            password.setError(Validators.password(password.getText().toString()));
            if(fullName.getError()==null&&email.getError()==null&&password.getError()==null)
                account.signUp(fullName.getText().toString(),email.getText().toString(),password.getText().toString());
        }),52);push(16);
        TextView login=center("Already have an account?  Log In",14,sub,400);login.setOnClickListener(v->go.accept("Log In"));
        login.setMinHeight(dp(48));add(login,48);
    }
    protected void logIn(){header("Welcome back!","Good to see you again","Welcome",null,null,32,false);
        add(portraitHero(145,true,false),170,14);
        EditText email=field("Email Address","","Person","youremail@dlsu.edu.ph",false,false,null,null);
        EditText password=field("Password","","Lock","",true,false,null,null);
        TextView forgot=text("Forgot password?",14,primary,700);forgot.setGravity(Gravity.END);forgot.setOnClickListener(v->go.accept("Reset Password"));
        forgot.setMinHeight(dp(40));add(forgot,40,8);
        add(button("Log In",()->{
            email.setError(Validators.email(email.getText().toString()));
            password.setError(password.getText().length()==0?"Enter your password.":null);
            if(email.getError()==null&&password.getError()==null)account.logIn(email.getText().toString(),password.getText().toString());
        }),52);gap(20);
        LinearLayout card=row();card.setBackground(shape());pad(card,12,12);card.setOnClickListener(v->go.accept("Create Account"));
        FrameLayout avatar=new FrameLayout(a);avatar.setContentDescription("Create a new account");
        avatar.addView(icon("Person",48,primary),new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.CENTER));
        card.addView(avatar,new LinearLayout.LayoutParams(dp(96),dp(72)));
        LinearLayout copy=col();copy.addView(section("New here?"));LinearLayout.LayoutParams p1=new LinearLayout.LayoutParams(-1,-2);p1.topMargin=dp(7);
        copy.addView(text("Create an account to start\nyour pet care journey.",13,sub),p1);
        LinearLayout.LayoutParams p2=new LinearLayout.LayoutParams(-1,-2);p2.topMargin=dp(12);
        copy.addView(text("Create Account  →",15,primary,700),p2);card.addView(copy,new LinearLayout.LayoutParams(0,-2,1));add(card,136);
    }
    protected void resetPassword(){header("Reset Password",null,"Log In",null,null,31,false);
        add(center("We'll send you a link to reset\nyour password."),44,12);
        EditText email=field("Email Address","","Person","youremail@dlsu.edu.ph",false,false,null,null);
        add(button("Send Reset Link",()->{email.setError(Validators.email(email.getText().toString()));
            if(email.getError()==null)account.sendPasswordReset(email.getText().toString());}),52,26);
        LinearLayout card=col();card.setBackground(shape());pad(card,18,18);card.addView(section("Didn't receive the email?"));
        for(String message:new String[]{"Check your spam folder","Make sure you entered the\ncorrect email","Try again in a few minutes"}){
            LinearLayout r=row();LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(32),dp(32));ip.rightMargin=dp(12);
            r.addView(icon("Check",25),ip);r.addView(text(message,14,sub));card.addView(r,new LinearLayout.LayoutParams(-1,dp(54)));}add(card);
    }
    protected void profile(){header("Profile",null,"More","Settings",()->go.accept("Account Settings"),30,true);
        add(portraitHero(130,true,true),150,8);
        add(center(prefs.getString("profile:name",""),20,ink,700),28,3);
        add(center(prefs.getString("profile:email",""),13,sub,400),24,16);
        // Name, phone, birthday, photo and a verified email make up the five steps.
        int done=account.isEmailVerified()?1:0;
        for(String key:new String[]{"name","phone","birthday","photo"}){String value=prefs.getString("profile:"+key,null);
            if(value!=null&&!value.trim().isEmpty())done++;}
        String progress=done==5?"All 5 completed":!account.isEmailVerified()?done+" of 5 completed · Verify your email":done+" of 5 completed";
        View complete=infoRow("Progress","Account Complete",progress,()->go.accept("Personal Information"));
        complete.setBackground(shape(elevated,20,true));add(complete,72,12);
        String[][] rows={{"Person","Personal Information","Personal Information"},{"Settings","Account Settings","Account Settings"},
                {"Bell","Notifications","Notifications"},{"Lock","Privacy & Security","QR Privacy"},
                {"Link","Linked Accounts","Account Settings"}};
        for(String[] item:rows)add(infoRow(item[0],item[1],()->go.accept(item[2])),56,5);
        gap(8);add(button("Log Out",()->account.logOut()),52);push(6);
    }
    protected void personalInformation(){header("Personal Information",null,"Profile");add(portraitHero(125,false,true),155,18);
        // Keys are the Firestore field names; MainActivity mirrors them into the profile:* preferences.
        Map<String,EditText> fields=new LinkedHashMap<>();
        fields.put("fullName",field("Full Name",prefs.getString("profile:name",""),"Person","Juan dela Cruz",false,false,null,null));
        // Changing the sign-in email belongs to Account Settings, so it is read-only here.
        EditText email=field("Email Address",prefs.getString("profile:email",""),"Mail");email.setFocusable(false);email.setAlpha(.6f);
        fields.put("phone",field("Phone Number",prefs.getString("profile:phone",""),"Phone","+63 912 345 6789",false,false,null,null));
        fields.put("birthday",field("Date of Birth",prefs.getString("profile:birthday",""),"Care","2004-09-25",false,false,null,null));
        fields.put("country",field("Country / Region",prefs.getString("profile:country",""),"Location","Philippines",false,false,
                Arrays.asList("Philippines","Singapore","Malaysia","Other"),null));
        gap(20);add(button("Save Changes",()->{EditText name=fields.get("fullName");
            name.setError(Validators.fullName(name.getText().toString()));if(name.getError()!=null)return;
            Map<String,String> values=new LinkedHashMap<>();
            for(Map.Entry<String,EditText> e:fields.entrySet())values.put(e.getKey(),e.getValue().getText().toString().trim());
            account.saveProfile(values);}),52);
    }
    protected void accountSettings(){header("Account Settings",null,"Profile");gap(12);
        add(infoRow("Lock","Change Password",this::changePasswordDialog),66,8);
        add(infoRow("Moon","App Theme",AppTheme.label(a),()->go.accept("App Theme")),72,8);
        add(infoRow("Globe","Language","English",()->preview("English is the available language in this frontend.")),72,8);
        add(infoRow("Database","Data & Storage",()->go.accept("Offline & Sync")),66,24);
        sectionLabel("Account");add(infoRow("Trash","Delete Account",null,"Chevron",coral,this::deleteAccountDialog),66);
    }
    /** Form inside an AlertDialog. */
    protected LinearLayout dialogForm(){LinearLayout form=col();pad(form,20,12,20,0);return form;}
    /** Red line for errors that don't belong to one field (e.g. offline); hidden until needed. */
    protected TextView dialogStatus(LinearLayout form){TextView status=text("",13,coral,600);status.setVisibility(View.GONE);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(8);form.addView(status,p);return status;}
    protected void showStatus(TextView status,String message){status.setText(message==null?"":message);
        status.setVisibility(message==null?View.GONE:View.VISIBLE);}
    protected AlertDialog showFormDialog(String title,LinearLayout form,String confirm){
        android.widget.ScrollView scroll=new android.widget.ScrollView(a);scroll.addView(form);
        return new AlertDialog.Builder(a).setTitle(title).setView(scroll).setNegativeButton("Cancel",null).setPositiveButton(confirm,null).show();}
    protected void changePasswordDialog(){
        LinearLayout form=dialogForm();
        EditText current=field("Current Password","","Lock","",true,false,null,form);
        EditText fresh=field("New Password","","Lock","",true,false,null,form);
        EditText confirm=field("Confirm New Password","","Lock","",true,false,null,form);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(8);
        form.addView(text("At least 8 characters, with a letter, a number and a special character.",12,sub),p);
        TextView status=dialogStatus(form);
        AlertDialog dialog=showFormDialog("Change Password",form,"Update");
        // Set after show() so a failed check keeps the dialog open.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String now=current.getText().toString(),next=fresh.getText().toString();
            current.setError(now.isEmpty()?"Enter your current password.":null);
            String rule=Validators.password(next);
            fresh.setError(rule!=null?rule:next.equals(now)?"Use a different password from your current one.":null);
            confirm.setError(confirm.getText().toString().equals(next)?null:"Passwords don't match.");
            showStatus(status,null);
            if(current.getError()==null&&fresh.getError()==null&&confirm.getError()==null)
                account.changePassword(now,next,error->{if(error==null)dialog.dismiss();
                    else if(error.startsWith("Current password"))current.setError(error);else showStatus(status,error);});
        });
    }
    protected void deleteAccountDialog(){
        LinearLayout form=dialogForm();
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(12);
        form.addView(text("This permanently deletes your PURRFOLIO account and profile. It can't be undone.\n\nEnter your password to confirm.",14,ink),p);
        EditText password=field("Current Password","","Lock","",true,false,null,form);
        TextView status=dialogStatus(form);
        AlertDialog dialog=showFormDialog("Delete Account?",form,"Delete");
        android.widget.Button delete=dialog.getButton(AlertDialog.BUTTON_POSITIVE);delete.setTextColor(coral);
        delete.setOnClickListener(v->{
            password.setError(password.getText().length()==0?"Enter your password.":null);
            showStatus(status,null);
            if(password.getError()==null)account.deleteAccount(password.getText().toString(),error->{if(error==null)dialog.dismiss();
                else if(error.startsWith("Current password"))password.setError(error);else showStatus(status,error);});
        });
    }
    /** One switch that mirrors users/{uid}.notifications.{field}; MainActivity saves it locally, then to Firestore. */
    protected View notificationRow(String kind,String label,String description,String field){
        return toggleRow(kind,label,description,UserRepository.NOTIFICATION_DEFAULTS.get(field),"notify:"+field,false,
                enabled->account.setNotification(field,enabled));}
    protected void notifications(){header("Notifications",null,"Profile");sectionLabel("Care Reminders");
        add(notificationRow("Bell","Care Reminders","Medication, feeding, playtime, etc.","careReminders"),70,22);
        sectionLabel("Updates");add(notificationRow("Megaphone","App Updates","New features and improvements","appUpdates"),70,4);
        add(notificationRow("Star","Tips & Insights","Pet care tips and recommendations","tips"),70,22);
        sectionLabel("Shared Care");add(notificationRow("Pets","Care Circle Activity","When someone updates a record","careCircle"),70,22);
        sectionLabel("Marketing");add(notificationRow("Mail","Product News","Occasional updates and offers","productNews"),70,14);
        add(art(R.drawable.pdf_notification_cat_transparent,76),76,4);
        add(center("We'll only notify you\nabout what matters.",14,ink,500),44);
    }
    public View build(String screen){
        activeScreen=screen;
        WindowCompat.setDecorFitsSystemWindows(a.getWindow(),false);
        WindowCompat.getInsetsController(a.getWindow(),a.getWindow().getDecorView()).setAppearanceLightStatusBars(!night);
        WindowCompat.getInsetsController(a.getWindow(),a.getWindow().getDecorView()).setAppearanceLightNavigationBars(!night);
        ScreenPhaseTwoBinding binding=ScreenPhaseTwoBinding.inflate(a.getLayoutInflater());
        LinearLayout root=binding.phaseTwoRoot;root.setBackgroundColor(bg);body=binding.phaseTwoBody;
        ViewCompat.setOnApplyWindowInsetsListener(root,(view,insets)->{
            androidx.core.graphics.Insets safe=insets.getInsets(WindowInsetsCompat.Type.systemBars()|
                    WindowInsetsCompat.Type.displayCutout()|WindowInsetsCompat.Type.ime());
            view.setPadding(safe.left,safe.top,safe.right,safe.bottom);return insets;});
        switch(screen){
            case "Create Account":createAccount();break;case "Log In":logIn();break;
            case "Reset Password":resetPassword();break;case "Profile":profile();break;
            case "Personal Information":personalInformation();break;
            case "Account Settings":accountSettings();break;case "Notifications":notifications();break;
            case "Add Your Pet":petForm(false);break;case "Edit Pet Profile":petForm(true);break;case "Pets":myPets();break;
            case "Care Circle":careCircle(false);break;case "Care Circle Access":careCircle(true);break;
            case "Voice Log":voiceLog();break;case "Sound Journal":soundJournal();break;
            case "Records":case "Paperless Inbox":records();break;case "Vaccination Card":vaccination();break;
            case "Browse Records":recordsSearch();break;case "Reminders":reminders();break;case "Calendar":calendar();break;
            case "Pet ID QR":petId();break;case "Scan Pet ID":scanPetId();break;case "Emergency":emergency();break;case "Offline & Sync":offline();break;
            case "Activity Log":activityLog();break;case "QR Privacy":privacy();break;case "More":more();break;
            default:throw new IllegalArgumentException("Screen not migrated: "+screen);
        }
        if(Arrays.asList("Create Account","Log In","Reset Password","Personal Information","Add Your Pet","Edit Pet Profile").contains(screen))
            binding.phaseTwoDock.setVisibility(View.GONE);
        else binding.phaseTwoDock.addView(new ReferenceScreens(a,pet,go,choose).dock(screen));
        root.setFocusableInTouchMode(true);root.requestFocus();ViewCompat.requestApplyInsets(root);return root;
    }
    protected void petForm(boolean edit){
        if(edit)header("Edit Pet Profile",null,"Pet Detail");
        else{LinearLayout top=row();top.addView(action("Back","Back",()->goBack.run()),new LinearLayout.LayoutParams(dp(44),dp(44)));
            top.addView(steps(4),new LinearLayout.LayoutParams(0,dp(44),1));
            TextView skip=text("Skip",14,primary,700);skip.setOnClickListener(v->go.accept("Home"));
            top.addView(skip,new LinearLayout.LayoutParams(dp(42),dp(44)));add(top,48,8);
            TextView title=heading("Add Your Pet");title.setGravity(Gravity.CENTER);add(title,44,4);
            add(center("Let's create their profile!",17,primary,600),28,10);}
        String photoUri=edit?pet.optString("photoUri"):pendingPetPhotoUri;
        add(petPhotoEditor(photoUri,edit?125:140,()->onPetPhoto.accept(!edit)),edit?145:166,12);
        Map<String,EditText> fields=new LinkedHashMap<>();
        fields.put("name",field("Pet Name",edit?name():"","Pets","Mochi",false,false,null,null));
        fields.put("species",field("Species",edit?pet.optString("species"):"Cat","Cat","",false,false,
                Arrays.asList("Cat","Dog","Rabbit","Other"),null));
        fields.put("breed",field("Breed",edit?pet.optString("breed"):"","Pets","Mixed Breed",false,false,null,null));
        fields.put("birthday",field("Birthday",edit?pet.optString("birthday"):"","Care","YYYY-MM-DD",false,false,null,null));
        EditText weight;
        if(edit){LinearLayout r=row(),left=col(),right=col();
            weight=field("Weight",prefs.getString("pet-ui-weight:"+name(),""),"Weight","kg",false,false,null,left);
            fields.put("sex",field("Sex",pet.optString("sex"),"Sex","",false,false,
                    Arrays.asList("Female","Male","Unknown"),right));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.rightMargin=dp(4);r.addView(left,lp);
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(0,-2,1);rp.leftMargin=dp(4);r.addView(right,rp);add(r);
            fields.put("notes",field("About "+name(),pet.optString("notes"),"Notes","",false,true,null,null));
        }else weight=field("Weight","","Weight","kg (optional)",false,false,null,null);
        gap(10);EditText finalWeight=weight;
        add(button(edit?"Save Changes":"Continue",()->{
            if(fields.get("name").getText().toString().trim().isEmpty()){
                fields.get("name").setError("Pet name is required");return;}
            Map<String,String> values=new LinkedHashMap<>();
            for(Map.Entry<String,EditText> entry:fields.entrySet())values.put(entry.getKey(),entry.getValue().getText().toString().trim());
            if(photoUri!=null&&!photoUri.isEmpty())values.put("photoUri",photoUri);
            prefs.edit().putString("pet-ui-weight:"+values.get("name"),finalWeight.getText().toString()).apply();
            savePet.accept(values,!edit);
        }),52);
    }
    protected void myPets(){header("My Pets",null,"Home","Plus",()->go.accept("Add Your Pet"),30,true);
        for(int i=0;i<pets.size();i++){final int index=i;JSONObject p=pets.get(i);
            String species=p.optString("species");
            petCard(p.optString("name"),species+" · "+(i==0?"2":"3")+" years old",
                    species.equals("Dog")?R.drawable.pdf_bailey:R.drawable.pdf_mochi,
                    p.optString("name").equals(name()),()->selectPet.accept(index));}
        if(pets.size()<4){petCard("Luna","1 year old · Rabbit · Demo",R.drawable.pdf_luna,false,
                ()->preview("Luna is a sample pet from the wireframe. Use Add Another Pet to create your own profile."));
            petCard("Simba","4 years old · Cat · Demo",R.drawable.pdf_simba,false,
                    ()->preview("Simba is a sample pet from the wireframe."));}
        gap(14);add(button("+  Add Another Pet",()->go.accept("Add Your Pet")),52);
    }
    protected void petCard(String label,String detail,int image,boolean selected,Runnable callback){
        LinearLayout r=row();GradientDrawable background=shape(selected?elevated:surface,24,true);
        if(selected)background.setStroke(dp(2),lavender);r.setBackground(background);pad(r,13,12);
        r.setOnClickListener(v->callback.run());
        LinearLayout.LayoutParams photo=new LinearLayout.LayoutParams(dp(82),dp(82));photo.rightMargin=dp(16);
        r.addView(portrait(image,82),photo);
        LinearLayout labels=col();labels.addView(heading(label,23));LinearLayout.LayoutParams d=new LinearLayout.LayoutParams(-1,-2);d.topMargin=dp(7);
        labels.addView(text(detail,13,sub),d);r.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        r.addView(icon("Chevron",24));add(r,110,12);
    }
    private static final String[][] CAREGIVERS={{"You","Owner"},{"Mom","Family"},{"Ate","Sitter"},{"Jam","Family"}};
    private static final int[] CAREGIVER_IMAGES={R.drawable.pdf_owner,R.drawable.pdf_mom,R.drawable.pdf_ate,R.drawable.pdf_jam};
    private String accessKey(String person,String permission){return "access:"+person.toLowerCase(Locale.ROOT)+":"+permission;}
    private boolean accessDefault(String person,String permission){
        if(permission.equals("logs"))return true;
        return permission.equals("view")&&!person.equals("Ate");
    }
    private String accessSummary(String person){
        if(person.equals("You"))return "Full access";
        int count=0;for(String permission:new String[]{"view","logs","reminders","documents"})
            if(prefs.getBoolean(accessKey(person,permission),accessDefault(person,permission)))count++;
        return count+" of 4 permissions";
    }
    /** Signed out (or no pet id yet): the original sample screens, clearly labeled. */
    private void sampleCareCircle(boolean access){
        if(access){
            String person=prefs.getString("ui:care-circle-person","Mom");
            String role="Family";int image=R.drawable.pdf_mom;
            for(int i=1;i<CAREGIVERS.length;i++)if(CAREGIVERS[i][0].equals(person)){
                role=CAREGIVERS[i][1];image=CAREGIVER_IMAGES[i];break;}
            header(person+"'s access",role+" · Local preview only","Care Circle");
            LinearLayout identity=row();identity.setBackground(shape());pad(identity,14,10);
            LinearLayout.LayoutParams photo=new LinearLayout.LayoutParams(dp(48),dp(48));photo.rightMargin=dp(14);
            identity.addView(portrait(image,48),photo);
            LinearLayout labels=col();labels.addView(text(person,17,ink,700));
            labels.addView(text("Care for "+name(),13,sub),new LinearLayout.LayoutParams(-1,-2));
            identity.addView(labels);add(identity,68,20);
            sectionLabel("Permissions",8);
            add(toggleRow("Document","View Profile & Records","Can view pet information",accessDefault(person,"view"),accessKey(person,"view"),true),65,4);
            add(toggleRow("Edit","Add & Edit Care Logs","Can update care activities",accessDefault(person,"logs"),accessKey(person,"logs"),true),65,4);
            add(toggleRow("Bell","Manage Reminders","Can create and edit reminders",false,accessKey(person,"reminders"),true),65,4);
            add(toggleRow("Folder","Manage Documents","Can add and edit documents",false,accessKey(person,"documents"),true),65,12);
            add(text("Changes save on this device only. No caregiver access has been granted.",13,sub),-2,20);
            add(button("View activity log",true,()->go.accept("Activity Log")),52);
        }else{
            header("Care Circle","People who help care for "+name()+".","More");
            add(text("Sample caregivers · Sign in to choose who can see and update "+name()+".",13,sub),-2,20);
            sectionLabel("People",8);
            for(int i=0;i<CAREGIVERS.length;i++){
                String person=CAREGIVERS[i][0],role=CAREGIVERS[i][1];
                LinearLayout r=row();r.setBackground(shape());pad(r,12,8);r.setMinimumHeight(dp(68));
                LinearLayout.LayoutParams photo=new LinearLayout.LayoutParams(dp(44),dp(44));photo.rightMargin=dp(14);
                r.addView(portrait(CAREGIVER_IMAGES[i],44),photo);
                LinearLayout labels=col();labels.addView(text(person,16,ink,700));
                LinearLayout.LayoutParams detail=new LinearLayout.LayoutParams(-1,-2);detail.topMargin=dp(3);
                labels.addView(text(role+" · "+accessSummary(person),13,sub),detail);
                r.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
                if(!person.equals("You")){
                    r.addView(icon("Chevron",22));r.setFocusable(true);
                    r.setContentDescription(person+", "+role+", "+accessSummary(person)+". View permissions.");
                    r.setOnClickListener(v->{prefs.edit().putString("ui:care-circle-person",person).apply();go.accept("Care Circle Access");});}
                add(r,-2,6);
            }
            gap(12);add(button("Add caregiver",()->notice("Sign in to add caregivers.")),52,12);
            add(button("View activity log",true,()->go.accept("Activity Log")),52);
        }
    }
    // ---- 11.1 Care Circle Access Control (live, Firestore pets/{petId}) ----
    private Runnable circleObserver;
    protected void careCircle(boolean access){
        CareCircleRepository repo=CareCircleRepository.get();
        repo.watch(pet.optString("id"));
        if(circleObserver==null){
            // Redraw this screen when the circle changes; stop once the screen is replaced.
            String shown=activeScreen;boolean[] gone={false};
            circleObserver=()->{if(!gone[0]&&shown.equals(activeScreen))go.accept(shown);};
            repo.observe(circleObserver);
            body.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                @Override public void onViewAttachedToWindow(View v){}
                @Override public void onViewDetachedFromWindow(View v){gone[0]=true;repo.unobserve(circleObserver);}});
        }
        switch(repo.status()){
            case SIGNED_OUT:sampleCareCircle(access);return;
            case LOADING:header("Care Circle","People who help care for "+name()+".","More");
                add(center("Loading care circle…"),-2,20);return;
            case ERROR:header("Care Circle","People who help care for "+name()+".","More");
                add(center("Couldn't load the care circle. Check your connection."),-2,16);
                add(button("Try again",()->{repo.stop();go.accept(activeScreen);}),52);return;
            case NO_ACCESS:header("Care Circle",null,"More");
                add(art(R.drawable.pdf_offline_cat,112),112,12);
                add(center("You don't have access to "+name()+" anymore. Ask the owner to add you to the care circle again."),-2,16);return;
            case NOT_SHARED:header("Care Circle","People who help care for "+name()+".","More");
                LinearLayout card=col();card.setBackground(shape());pad(card,16,14);
                card.addView(text("Only you can see "+name()+"'s profile and records.",15,ink,700));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(6);
                card.addView(text("Share "+name()+" to add family members or sitters. You choose exactly what each person can see and do, and you can remove them at any time.",13,sub),lp);
                add(card,-2,16);
                add(button("Share with caregivers",()->repo.share(pet.optString("id"),name(),error->{
                    if(error!=null)notice(error);})),52);return;
            case UNCONFIRMED:header("Care Circle","People who help care for "+name()+".","More");
                LinearLayout unsure=col();unsure.setBackground(shape());pad(unsure,16,14);
                unsure.addView(text("Couldn't check sharing for "+name()+".",15,ink,700));
                LinearLayout.LayoutParams unsureLp=new LinearLayout.LayoutParams(-1,-2);unsureLp.topMargin=dp(6);
                unsure.addView(text(name()+" may not be shared yet. If it's your pet, share it to add family members or sitters. If someone else shares "+name()+" with you, ask them to add you.",13,sub),unsureLp);
                add(unsure,-2,16);
                add(button("Share with caregivers",()->repo.share(pet.optString("id"),name(),error->{
                    if(error!=null)notice(error);})),52,10);
                add(button("Try again",true,()->{repo.stop();go.accept(activeScreen);}),52);return;
            default:if(access)circlePermissions(repo);else circleMembers(repo);
        }
    }
    private View initialBadge(String name,int size){
        TextView t=text(name.isEmpty()?"?":name.substring(0,1).toUpperCase(Locale.ROOT),size*0.42f,color("#24192E"),700,true);
        t.setGravity(Gravity.CENTER);t.setBackground(shape(lavender,size,false));
        t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return t;}
    private void circleMembers(CareCircleRepository repo){
        CareAccess.Circle circle=repo.circle();String me=CareCircleRepository.uid();boolean owner=repo.isOwner();
        header("Care Circle","People who help care for "+name()+".","More");
        CareAccess.Member ownerMember=circle.member(circle.ownerId);
        add(text(owner?"You decide who can see and update "+name()+". Changes apply right away."
                :"Shared by "+(ownerMember==null?"the owner":ownerMember.name)+". Only the owner can change access.",13,sub),-2,20);
        sectionLabel("People",8);
        for(CareAccess.Member m:circle.members){
            LinearLayout r=row();r.setBackground(shape());pad(r,12,8);r.setMinimumHeight(dp(68));
            LinearLayout.LayoutParams photo=new LinearLayout.LayoutParams(dp(44),dp(44));photo.rightMargin=dp(14);
            r.addView(initialBadge(m.name,44),photo);
            LinearLayout labels=col();labels.addView(text(m.name+(m.uid.equals(me)?" (You)":""),16,ink,700));
            LinearLayout.LayoutParams detail=new LinearLayout.LayoutParams(-1,-2);detail.topMargin=dp(3);
            labels.addView(text(m.role+" · "+m.summary(),13,sub),detail);
            r.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
            if(!m.owner){
                r.addView(icon("Chevron",22));r.setFocusable(true);
                r.setContentDescription(m.name+", "+m.role+", "+m.summary()+(owner?". Change permissions.":". View permissions."));
                r.setOnClickListener(v->{prefs.edit().putString("ui:care-circle-uid",m.uid).apply();go.accept("Care Circle Access");});
            }else r.setContentDescription(m.name+", owner, full access");
            add(r,-2,6);
        }
        if(circle.members.size()==1)add(text("No caregivers yet.",13,sub),-2,6);
        gap(12);
        if(owner)add(button("Add caregiver",()->addCaregiverDialog(repo)),52,12);
        else add(button("Leave care circle",true,coral,()->new AlertDialog.Builder(a).setTitle("Leave "+name()+"'s care circle?")
                .setMessage("You'll lose access to "+name()+"'s profile and records until the owner adds you again.")
                .setNegativeButton("Cancel",null).setPositiveButton("Leave",(d,w)->repo.leave(error->{
                    if(error!=null)notice(error);else notice("You left "+name()+"'s care circle.");})).show()),52,12);
        add(button("View activity log",true,()->go.accept("Activity Log")),52);
    }
    private void circlePermissions(CareCircleRepository repo){
        CareAccess.Circle circle=repo.circle();boolean owner=repo.isOwner();
        CareAccess.Member m=circle.member(prefs.getString("ui:care-circle-uid",""));
        if(m==null||m.owner){header("Care Circle",null,"Care Circle");
            add(center("This person is no longer in "+name()+"'s care circle."),-2,16);
            add(button("Back to care circle",()->go.accept("Care Circle")),52);return;}
        header(m.name+"'s access",m.role+(owner?" · Changes apply right away":" · Set by the owner"),"Care Circle");
        LinearLayout identity=row();identity.setBackground(shape());pad(identity,14,10);
        LinearLayout.LayoutParams photo=new LinearLayout.LayoutParams(dp(48),dp(48));photo.rightMargin=dp(14);
        identity.addView(initialBadge(m.name,48),photo);
        LinearLayout labels=col();labels.addView(text(m.name,17,ink,700));
        labels.addView(text("Care for "+name(),13,sub),new LinearLayout.LayoutParams(-1,-2));
        identity.addView(labels);add(identity,68,20);
        sectionLabel("Permissions",8);
        String[][] rows={{CareAccess.VIEW,"Document","Can view pet information and records"},
                {CareAccess.LOGS,"Edit","Can add and edit care activities"},
                {CareAccess.REMINDERS,"Bell","Can create and edit reminders"},
                {CareAccess.DOCUMENTS,"Folder","Can add, edit and delete documents"}};
        for(int i=0;i<rows.length;i++){String permission=rows[i][0];
            View r=toggleRow(rows[i][1],CareAccess.label(permission),rows[i][2],m.has(permission),
                    "circle:unused:"+permission,false,
                    allowed->repo.setPermission(m.uid,permission,allowed,error->{
                        if(error!=null){notice(error);go.accept(activeScreen);}}));
            if(!owner){View toggle=((LinearLayout)r).getChildAt(2);toggle.setEnabled(false);r.setAlpha(0.75f);}
            add(r,65,i==rows.length-1?12:4);
        }
        add(text(owner?"Turning off View Profile & Records hides "+name()+"'s records from "+m.name
                +". Removing them takes away all access."
                :"Only the owner can change these permissions.",13,sub),-2,20);
        if(owner)add(button("Remove from care circle",true,coral,()->new AlertDialog.Builder(a)
                .setTitle("Remove "+m.name+"?")
                .setMessage(m.name+" will immediately lose access to "+name()+"'s profile and records.")
                .setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->repo.removeCaregiver(m.uid,error->{
                    if(error!=null)notice(error);else{notice(m.name+" was removed.");go.accept("Care Circle");}})).show()),52,12);
        add(button("View activity log",true,()->go.accept("Activity Log")),52);
    }
    private void addCaregiverDialog(CareCircleRepository repo){
        LinearLayout form=col();pad(form,20,10,20,0);
        EditText email=new EditText(a);email.setHint("Their PURRFOLIO account email");email.setSingleLine(true);
        email.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);form.addView(email);
        TextView roleLabel=text("Role",13,sub);roleLabel.setPadding(0,dp(12),0,dp(4));form.addView(roleLabel);
        android.widget.RadioGroup roles=new android.widget.RadioGroup(a);
        for(String role:CareAccess.ROLES){android.widget.RadioButton option=new android.widget.RadioButton(a);
            option.setId(View.generateViewId());option.setText(role.equals(CareAccess.ROLE_FAMILY)
                    ?"Family · can view records and log care":"Sitter · can log care only");
            option.setTag(role);roles.addView(option);if(role.equals(CareAccess.ROLE_FAMILY))roles.check(option.getId());}
        form.addView(roles);
        TextView hint=text("You can change their permissions after adding them.",12,sub);hint.setPadding(0,dp(8),0,0);form.addView(hint);
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle("Add caregiver").setView(form)
                .setNegativeButton("Cancel",null).setPositiveButton("Add",null).create();
        dialog.setOnShowListener(shown->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String value=email.getText().toString().trim();
            if(!CareAccess.looksLikeEmail(value)){email.setError("Enter a valid email address.");return;}
            View checked=roles.findViewById(roles.getCheckedRadioButtonId());
            String role=checked==null?CareAccess.ROLE_FAMILY:(String)checked.getTag();
            v.setEnabled(false);
            repo.addCaregiver(value,role,error->{
                v.setEnabled(true);
                if(error!=null){email.setError(error);return;}
                dialog.dismiss();notice("Caregiver added.");});
        }));
        dialog.show();
    }
    protected void voiceLog(){header("Voice Log","Describe the care activity in your own words.","Care");
        add(new Waveform(a,primary),90,20);add(button("Record voice",()->recognizeVoice.run()),52,12);
        EditText transcript=field("Or type what happened","","Mic","Fed "+name()+" one cup at 7:30 AM",false,true,null,null);
        add(button("Continue with text",true,()->{String value=transcript.getText().toString().trim();
            if(value.isEmpty())notice("Describe the care activity first.");else captureVoice.accept(value);}),52);
    }
    protected void soundJournal(){header("Sound Event Journal","Record a sound and describe what you heard.","Care");
        add(new Waveform(a,primary,true),180,12);add(button("Start / stop recording",()->toggleSoundRecording.run()),52,18);
        sectionLabel("Recent Recordings");List<JSONObject> recordings=soundRows.get();
        if(recordings.isEmpty())add(center("No sound observations saved for "+name()+" yet."),60);
        for(JSONObject entry:recordings){long duration=entry.optLong("durationMs")/1000;
            add(infoRow("Play",entry.optString("text"),duration+"s · "+entry.optString("date"),"More",primary,
                    ()->playRecording.accept(entry)),70,5);}
        add(center("Tap a recording to play it. Edit or delete it from Care History."),52);
    }
    protected static final class SampleDocument {
        final String name,date,type,tint;
        SampleDocument(String name,String date,String type,String tint){this.name=name;this.date=date;this.type=type;this.tint=tint;}
    }
    protected final List<SampleDocument> documents=Arrays.asList(
            new SampleDocument("Vaccination Card","Sep 12, 2026","Vaccinations","#F3B6D7"),
            new SampleDocument("Vet Receipt","Aug 28, 2026","Documents","#D8B4F8"),
            new SampleDocument("Prescription","Aug 10, 2026","Medications","#FFD0BC"),
            new SampleDocument("Vet Visit Notes","Jul 15, 2026","Appointments","#9BCBFF"));
    protected View documentRow(SampleDocument d,boolean tag){LinearLayout r=row();r.setBackground(shape());pad(r,13,9);
        r.setOnClickListener(v->{if(d.name.equals("Vaccination Card"))go.accept("Vaccination Card");
            else preview(d.name+" is a sample document. No file is attached.");});
        LinearLayout.LayoutParams iconParams=new LinearLayout.LayoutParams(dp(34),dp(36));iconParams.rightMargin=dp(14);
        r.addView(icon("Document",32,color(d.tint)),iconParams);
        LinearLayout copy=col();copy.addView(text(d.name,14,ink,700));
        LinearLayout.LayoutParams date=new LinearLayout.LayoutParams(-1,-2);date.topMargin=dp(5);
        copy.addView(text(d.date,12,sub),date);r.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
        if(tag){String type=d.type.endsWith("s")?d.type.substring(0,d.type.length()-1):d.type;
            TextView label=text(type,10,primary,500);label.setBackground(shape(elevated,18,false));pad(label,7,5);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.rightMargin=dp(7);r.addView(label,p);}
        r.addView(icon(tag?"Chevron":"More",20));return r;
    }
    protected void records(){header("Pet Records","Keep all of "+name()+"'s important\ndocuments in one place.","More");
        LinearLayout identity=row();identity.setBackground(shape(elevated,20,true));pad(identity,12,8);identity.setOnClickListener(v->choose.run());
        LinearLayout.LayoutParams portraitParams=new LinearLayout.LayoutParams(dp(58),dp(58));portraitParams.rightMargin=dp(16);
        identity.addView(new PetUi(a).portrait(pet.optString("photoUri"),pet.optString("species"),
                58,name()+"'s photo"),portraitParams);
        LinearLayout copy=col();copy.addView(heading(name(),23));copy.addView(text(pet.optString("species")+" · 2 years old",12,sub));
        identity.addView(copy,new LinearLayout.LayoutParams(0,-2,1));identity.addView(icon("Down",24));add(identity,80,12);
        // Each chip opens Search Records with that filter; receipts are documents.
        add(chips(Arrays.asList("All","Vaccinations","Medications","Receipts"),v->openRecordSearch(v.equals("Receipts")?"Documents":v)),38,16);
        LinearLayout upload=col();upload.setBackground(shape(elevated,24,true));pad(upload,16,14);upload.setGravity(Gravity.CENTER);
        upload.addView(art(R.drawable.pdf_folder,118),new LinearLayout.LayoutParams(-1,dp(118)));
        TextView title=section("Scan or upload a document");title.setGravity(Gravity.CENTER);upload.addView(title,new LinearLayout.LayoutParams(-1,dp(32)));
        upload.addView(center("Vaccination cards, prescriptions,\nreceipts, and more."),new LinearLayout.LayoutParams(-1,dp(45)));
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,dp(48));bp.topMargin=dp(8);
        upload.addView(button("Add Document",()->go.accept("Add Document")),bp);
        add(upload,278,18);
        LinearLayout h=row();h.addView(section("Recent Documents"),new LinearLayout.LayoutParams(0,-2,1));
        TextView all=text("See All",12,primary,700);all.setOnClickListener(v->go.accept("Paperless Inbox"));h.addView(all);add(h,28,8);
        recentDocuments();
    }
    /** "Recent Documents": the pet's two newest real documents (phone and online), or the samples when it has none. */
    private void recentDocuments(){
        String petId=pet.optString("id");BackendHub hub=BackendHub.get();
        List<PetRef> petRefs=new ArrayList<>();
        for(JSONObject p:pets)if(!p.optString("id").isEmpty())petRefs.add(new PetRef(p.optString("id"),p.optString("name","Pet")));
        hub.start(a,petRefs);hub.watchDocuments(petId);
        LinearLayout list=col();add(list);
        Runnable draw=()->{list.removeAllViews();
            List<DocumentRow> rows=DocumentRow.merge(hub.documents(),
                    LocalDocumentRepository.inPreferences(prefs).forPet(petId));
            for(int i=0;i<Math.min(2,rows.size());i++){
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(66));p.bottomMargin=dp(5);
                list.addView(realDocumentRow(rows.get(i)),p);}
            if(rows.isEmpty()){
                for(int i=0;i<2;i++){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(66));p.bottomMargin=dp(5);
                    list.addView(documentRow(documents.get(i),false),p);}
                TextView label=text("Sample documents",11,sub,500);label.setGravity(Gravity.END);
                list.addView(label,new LinearLayout.LayoutParams(-1,dp(18)));}};
        draw.run();
        // Online documents arrive from Firestore after the screen opens (and change live).
        hub.observe(draw);
        list.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            @Override public void onViewAttachedToWindow(View v){}
            @Override public void onViewDetachedFromWindow(View v){hub.unobserve(draw);}});
    }
    /** A saved document drawn like a sample row. A phone document opens its saved copy, an online one opens in a viewer. */
    private View realDocumentRow(DocumentRow d){LinearLayout r=row();r.setBackground(shape());pad(r,13,9);
        r.setOnClickListener(v->{if(d.isLocal())DocumentFileStore.open(a,d.local);else DocumentRepository.view(a,d.online);});
        LinearLayout.LayoutParams iconParams=new LinearLayout.LayoutParams(dp(34),dp(36));iconParams.rightMargin=dp(14);
        r.addView(icon(d.looksLikeImage()?"Photo":"Document",32),iconParams);
        LinearLayout copy=col();copy.addView(text(d.title(),14,ink,700));
        LinearLayout.LayoutParams date=new LinearLayout.LayoutParams(-1,-2);date.topMargin=dp(5);
        String when=new SimpleDateFormat("MMM d, yyyy",Locale.US).format(new java.util.Date(d.addedAt()));
        copy.addView(text(when+(d.isLocal()?" · On this phone":""),12,sub),date);
        r.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
        r.addView(icon("Chevron",20));return r;
    }
    protected void vaccination(){header("Vaccination Card","Added on Sep 12, 2026 · Sample document","Records","More",
            ()->preview("This document is a supplied wireframe sample."),30,false);
        LinearLayout card=col();card.setBackground(shape());pad(card,11,11);
        ImageView image=art(R.drawable.pdf_vaccine_record,330);
        image.setContentDescription("Sample vaccination record from the PDF; not a clinical record for this pet");
        card.addView(image,new LinearLayout.LayoutParams(-1,dp(330)));
        LinearLayout meta=row();meta.addView(icon("Document",32,pink),new LinearLayout.LayoutParams(dp(42),dp(48)));
        LinearLayout labels=col();labels.addView(text("Vaccination Card",15,ink,700));labels.addView(text("Sep 12, 2026 · 2.4 MB · PDF",12,sub));
        meta.addView(labels);card.addView(meta,new LinearLayout.LayoutParams(-1,dp(64)));add(card,-2,6);
        LinearLayout actions=col();actions.setBackground(shape());pad(actions,2,3);
        String[][] items={{"Expand","View Full Screen"},{"Download","Download"},{"Share","Share"},{"Edit","Rename"},{"Trash","Delete"}};
        for(int i=0;i<items.length;i++){final int index=i;String kind=items[i][0],label=items[i][1];
            View item=infoRow(kind,label,null,"",i>=3?coral:primary,()->{
                if(index==0){ImageView full=new ImageView(a);full.setImageResource(R.drawable.pdf_vaccine_record);
                    full.setAdjustViewBounds(true);full.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    new AlertDialog.Builder(a).setTitle("Sample vaccination record").setView(full).setPositiveButton("Close",null).show();}
                else preview(label+" requires an attached document. This is a visual sample; no file was changed or shared.");});
            item.setBackground(null);actions.addView(item,new LinearLayout.LayoutParams(-1,dp(46)));
            if(i<4){View divider=new View(a);divider.setBackgroundColor(outline);
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(1));p.leftMargin=dp(16);p.rightMargin=dp(16);actions.addView(divider,p);}}
        add(actions);
    }
    protected void drawTypeSelection(ViewGroup container,String selected){for(int i=0;i<container.getChildCount();i++){
        View child=container.getChildAt(i);if(child instanceof ViewGroup)drawTypeSelection((ViewGroup)child,selected);
        else if(child instanceof TextView){TextView t=(TextView)child;boolean active=t.getText().toString().equals(selected);
            t.setBackground(shape(active?lavender:surface,24,true));t.setTextColor(active?color("#24192E"):ink);}}}
    // ---- 5.4 Search & Filter Records ----
    /** Type chip that Browse Records opens with; set by the chips on the Records screen and used once. */
    protected static final String RECORD_TYPE_PREF="ui:records-type";
    private static final String[][] RECORD_TYPE_CHIPS={{"All","Medications","Vaccinations"},{"Appointments","Care Logs"},{"Documents","Observations"}};
    private static final String[][] RECORD_DATE_CHIPS={{"All","This Month","Last 3 Months"},{"Last Year","Custom"}};
    protected void openRecordSearch(String typeLabel){prefs.edit().putString(RECORD_TYPE_PREF,typeLabel).apply();go.accept("Browse Records");}
    protected void recordsSearch(){header("Search Records","Find "+name()+"'s care logs, visits,\nmedications, and more.","Records");
        // Every record of the selected pet (care logs on the phone, plus documents and reminders from
        // Firestore once they load); the filters below only narrow this list.
        String petId=pet.optString("id");BackendHub hub=BackendHub.get();
        List<PetRef> petRefs=new ArrayList<>();
        for(JSONObject p:pets)if(!p.optString("id").isEmpty())petRefs.add(new PetRef(p.optString("id"),p.optString("name","Pet")));
        hub.start(a,petRefs);hub.watchDocuments(petId);
        List<PetRecord> petRecords=new ArrayList<>();
        Runnable collect=()->{List<PetRecord> all=new ArrayList<>(RecordSearch.fromCareLogs(logs));
            all.addAll(RecordSearch.fromDocuments(hub.documents()));all.addAll(RecordSearch.fromReminders(hub.reminders()));
            petRecords.clear();petRecords.addAll(RecordSearch.filter(all,petId,null,RecordSearch.DateRange.ALL,""));};
        collect.run();
        // Used once, so opening search from anywhere else (e.g. More) starts with no filters.
        String savedType=prefs.getString(RECORD_TYPE_PREF,"All");prefs.edit().remove(RECORD_TYPE_PREF).apply();
        final String[] selectedType={PetRecord.Type.fromLabel(savedType)==null?"All":savedType},selectedDate={"All"};
        final RecordSearch.DateRange[] customRange={null};
        final Runnable[] refresh={null},clearFilters={null};

        LinearLayout search=row();EditText query=new EditText(a);query.setHint("Search records");query.setContentDescription("Search records by keyword");
        query.setTextSize(15);BrandType.apply(query,false,400);query.setTextColor(ink);query.setHintTextColor(sub);
        query.setBackground(shape(surface,30,true));query.setSingleLine();pad(query,18,10);
        search.addView(query,new LinearLayout.LayoutParams(0,dp(48),1));
        TextView filterButton=text("Filters",14,primary,700);filterButton.setGravity(Gravity.CENTER);
        filterButton.setContentDescription("Filter records by type and date");filterButton.setBackground(shape(elevated,24,true));
        LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(dp(88),dp(48));fp.leftMargin=dp(10);search.addView(filterButton,fp);add(search,48,8);
        TextView activeFilters=text("",13,sub,600);activeFilters.setVisibility(View.GONE);
        activeFilters.setMinHeight(dp(36));activeFilters.setGravity(Gravity.CENTER_VERTICAL);add(activeFilters,-2,12);
        LinearLayout resultsHeader=row();TextView count=section("Results");resultsHeader.addView(count,new LinearLayout.LayoutParams(0,-2,1));
        TextView export=text("Export",13,primary,700);export.setContentDescription("Share or export these results");
        export.setGravity(Gravity.CENTER_VERTICAL);pad(export,10,0);resultsHeader.addView(export,new LinearLayout.LayoutParams(-2,dp(40)));
        add(resultsHeader,40,4);LinearLayout results=col();add(results);
        final List<PetRecord> shown=new ArrayList<>(); // what the results list shows, i.e. what Export shares

        refresh[0]=()->{results.removeAllViews();
            PetRecord.Type type=PetRecord.Type.fromLabel(selectedType[0]);
            RecordSearch.DateRange range=customRange[0]!=null&&selectedDate[0].equals("Custom")?customRange[0]:
                    RecordSearch.DateRange.forLabel(selectedDate[0],System.currentTimeMillis());
            List<PetRecord> matches=RecordSearch.filter(petRecords,null,type,range,query.getText().toString());
            count.setText(matches.size()==1?"1 Result":matches.size()+" Results");shown.clear();shown.addAll(matches);
            boolean filtered=!selectedType[0].equals("All")||!selectedDate[0].equals("All");
            filterButton.setText(filtered?"Filters •":"Filters");
            activeFilters.setText((selectedType[0].equals("All")?"All types":selectedType[0])+"  ·  "+
                    (selectedDate[0].equals("Custom")&&customRange[0]!=null?rangeText(customRange[0]):selectedDate[0]));
            activeFilters.setVisibility(filtered?View.VISIBLE:View.GONE);
            for(PetRecord record:matches){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(5);
                results.addView(recordRow(record),p);}
            if(matches.isEmpty())results.addView(emptyRecords(petRecords.isEmpty(),type,clearFilters[0]));};
        clearFilters[0]=()->{selectedType[0]="All";selectedDate[0]="All";customRange[0]=null;
            if(query.getText().length()>0)query.setText("");else refresh[0].run();};
        filterButton.setOnClickListener(v->{
            LinearLayout panel=col();pad(panel,20,8);
            panel.addView(section("Record type"),new LinearLayout.LayoutParams(-1,dp(36)));
            LinearLayout typeControls=col();panel.addView(typeControls);
            LinearLayout.LayoutParams dateHeading=new LinearLayout.LayoutParams(-1,dp(44));dateHeading.topMargin=dp(12);
            panel.addView(section("Date"),dateHeading);
            LinearLayout dateControls=col();panel.addView(dateControls);
            drawRecordChips(typeControls,RECORD_TYPE_CHIPS,selectedType[0],value->{selectedType[0]=value;refresh[0].run();});
            drawRecordChips(dateControls,RECORD_DATE_CHIPS,selectedDate[0],value->{
                if(!value.equals("Custom")){selectedDate[0]=value;customRange[0]=null;refresh[0].run();return;}
                pickDateRange(range->{selectedDate[0]="Custom";customRange[0]=range;
                    drawTypeSelection(dateControls,"Custom");refresh[0].run();},
                    ()->drawTypeSelection(dateControls,selectedDate[0]));});
            ScrollView scroll=new ScrollView(a);scroll.addView(panel);
            new AlertDialog.Builder(a).setTitle("Filter records").setView(scroll)
                    .setPositiveButton("Done",null)
                    .setNeutralButton("Clear filters",(dialog,which)->clearFilters[0].run()).show();});
        export.setOnClickListener(v->{
            if(shown.isEmpty()){notice("No records to export. Try changing the filters.");return;}
            String keyword=query.getText().toString().trim();
            String filters=(selectedType[0].equals("All")?"All types":selectedType[0])+" · "+
                    (selectedDate[0].equals("Custom")&&customRange[0]!=null?rangeText(customRange[0]):
                            selectedDate[0].equals("All")?"All dates":selectedDate[0])+
                    (keyword.isEmpty()?"":" · “"+keyword+"”");
            exportRecords(new ArrayList<>(shown),filters);});
        query.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void afterTextChanged(Editable s){}public void onTextChanged(CharSequence s,int start,int before,int count){refresh[0].run();}});
        refresh[0].run();
        // Documents and reminders arrive from Firestore after the screen opens (and change live).
        Runnable reload=()->{collect.run();refresh[0].run();};hub.observe(reload);
        results.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            @Override public void onViewAttachedToWindow(View v){}
            @Override public void onViewDetachedFromWindow(View v){hub.unobserve(reload);}});
    }
    // ---- 5.5 Share / Export Records ----
    /** Lets the user pick what to include and a format, then share the results or save them to the device. */
    private void exportRecords(List<PetRecord> records,String filters){
        LinearLayout box=col();pad(box,22,6);
        CheckBox petDetails=new CheckBox(a),recordNotes=new CheckBox(a),ownerContact=new CheckBox(a);
        petDetails.setText("Pet details");petDetails.setChecked(true);
        recordNotes.setText("Notes on each record");recordNotes.setChecked(true);
        ownerContact.setText("My contact details (name, phone, email)");ownerContact.setChecked(false);
        box.addView(petDetails);box.addView(recordNotes);box.addView(ownerContact);
        TextView privacy=new TextView(a);privacy.setText("Your contact details are only included when you tick this.");
        privacy.setTextSize(12);privacy.setAlpha(.7f);box.addView(privacy);
        TextView formatLabel=new TextView(a);formatLabel.setText("Format");formatLabel.setTextSize(14);
        formatLabel.setTypeface(null,android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams labelParams=new LinearLayout.LayoutParams(-2,-2);labelParams.topMargin=dp(14);box.addView(formatLabel,labelParams);
        RadioGroup format=new RadioGroup(a);RadioButton pdf=new RadioButton(a),plain=new RadioButton(a);
        pdf.setId(View.generateViewId());plain.setId(View.generateViewId());
        pdf.setText("PDF document");plain.setText("Plain text");format.addView(pdf);format.addView(plain);format.check(pdf.getId());
        box.addView(format);
        Supplier<RecordExport.Summary> summary=()->{
            RecordExport.Options options=new RecordExport.Options();
            options.includePetDetails=petDetails.isChecked();options.includeRecordDetails=recordNotes.isChecked();
            options.includeOwnerContact=ownerContact.isChecked();
            RecordExport.Owner owner=new RecordExport.Owner(prefs.getString("profile:name",""),
                    prefs.getString("profile:phone",""),prefs.getString("profile:email",""));
            return RecordExport.build(Pet.fromJson(pet),owner,records,filters,options,System.currentTimeMillis(),Locale.getDefault());};
        new AlertDialog.Builder(a).setTitle(records.size()==1?"Export 1 record":"Export "+records.size()+" records").setView(box)
                .setPositiveButton("Share",(d,w)->ExportFiles.share(a,summary.get(),pdf.isChecked()))
                .setNeutralButton("Save to device",(d,w)->ExportFiles.save(a,summary.get(),pdf.isChecked()))
                .setNegativeButton("Cancel",null).show();
    }
    private void drawRecordChips(LinearLayout container,String[][] groups,String selected,Consumer<String> onSelect){
        container.removeAllViews();for(String[] labels:groups)container.addView(chips(Arrays.asList(labels),selected,value->{
            drawTypeSelection(container,value);onSelect.accept(value);}),new LinearLayout.LayoutParams(-1,dp(42)));
    }
    /** Asks for the first and then the last day; the range includes both whole days. */
    private void pickDateRange(Consumer<RecordSearch.DateRange> picked,Runnable cancelled){
        Calendar today=Calendar.getInstance();
        DatePickerDialog from=new DatePickerDialog(a,(view,year,month,day)->{
            Calendar start=Calendar.getInstance();start.set(year,month,day);
            DatePickerDialog to=new DatePickerDialog(a,(view2,year2,month2,day2)->{
                Calendar end=Calendar.getInstance();end.set(year2,month2,day2);
                picked.accept(RecordSearch.DateRange.custom(start.getTimeInMillis(),end.getTimeInMillis()));},year,month,day);
            to.setTitle("To");to.setOnCancelListener(d->cancelled.run());notice("Now choose the last day.");to.show();
        },today.get(Calendar.YEAR),today.get(Calendar.MONTH),today.get(Calendar.DAY_OF_MONTH));
        from.setTitle("From");from.setOnCancelListener(d->cancelled.run());notice("Choose the first day.");from.show();
    }
    private String rangeText(RecordSearch.DateRange range){SimpleDateFormat day=new SimpleDateFormat("MMM d, yyyy",Locale.getDefault());
        String first=day.format(new java.util.Date(range.from)),last=day.format(new java.util.Date(range.to-1));
        return first.equals(last)?first:first+" – "+last;}
    private String recordTime(PetRecord record){return record.hasTime()?
            new SimpleDateFormat("MMM d, yyyy · h:mm a",Locale.getDefault()).format(new java.util.Date(record.timeMillis)):"No date";}
    private String recordIcon(PetRecord record){switch(record.type){
        case MEDICATIONS:return "Medication";case VACCINATIONS:return "Medical";case APPOINTMENTS:return "Vet Visit";
        case DOCUMENTS:return "Document";case OBSERVATIONS:return "Wave";
        default:return CARE_KINDS.contains(record.title)?record.title:"Notes";}}
    protected View recordRow(PetRecord record){LinearLayout r=row();r.setBackground(shape());pad(r,14,12);r.setMinimumHeight(dp(68));
        r.setFocusable(true);r.setOnClickListener(v->openRecord(record));
        LinearLayout.LayoutParams iconParams=new LinearLayout.LayoutParams(dp(34),dp(36));iconParams.rightMargin=dp(14);
        r.addView(icon(recordIcon(record),32),iconParams);
        LinearLayout copy=col();copy.addView(text(record.title,16,ink,700));
        TextView detail=text(record.type.label+" · "+recordTime(record)+(record.detail.isEmpty()?"":" · "+record.detail),12,sub);
        detail.setMaxLines(2);detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams dp5=new LinearLayout.LayoutParams(-1,-2);dp5.topMargin=dp(5);copy.addView(detail,dp5);
        r.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
        String tag=record.type.label.endsWith("s")?record.type.label.substring(0,record.type.label.length()-1):record.type.label;
        r.addView(icon("Chevron",20));
        r.setContentDescription(tag+": "+record.title+", "+recordTime(record)+(record.detail.isEmpty()?"":", "+record.detail));
        return r;
    }
    /** Shows a record's details; care logs can be edited or deleted from Care History. */
    protected void openRecord(PetRecord record){
        JSONObject entry=null;for(JSONObject log:logs)if(log.optString("id").equals(record.id)){entry=log;break;}
        StringBuilder message=new StringBuilder(recordTime(record)).append("\n").append(record.type.label);
        if(!record.detail.isEmpty())message.append("\n\n").append(record.detail);
        AlertDialog.Builder dialog=new AlertDialog.Builder(a).setTitle(record.title).setMessage(message).setPositiveButton("Close",null);
        if(PetRecord.SOURCE_CARE_LOG.equals(record.source))dialog.setNegativeButton("Open Care History",(d,w)->go.accept("Care History"));
        else if(PetRecord.SOURCE_REMINDER.equals(record.source))dialog.setNegativeButton("Open Reminders",(d,w)->go.accept("Reminders"));
        else if(PetRecord.SOURCE_DOCUMENT.equals(record.source)){
            for(PetDocument document:BackendHub.get().documents())if(document.id.equals(record.id)){
                dialog.setNegativeButton("View Document",(d,w)->DocumentRepository.view(a,document));break;}}
        JSONObject recording=entry;
        if(recording!=null&&!recording.optString("audioFile").isEmpty())dialog.setNeutralButton("Play",(d,w)->playRecording.accept(recording));
        dialog.show();
    }
    private View emptyRecords(boolean noRecordsAtAll,PetRecord.Type type,Runnable clearFilters){
        LinearLayout box=col();box.setGravity(Gravity.CENTER);box.setBackground(shape());pad(box,18,18);
        String message;
        if(noRecordsAtAll)message="No records for "+name()+" yet.\nLog care and it will show up here.";
        else if(type==PetRecord.Type.VACCINATIONS||type==PetRecord.Type.DOCUMENTS)
            message="No "+type.label.toLowerCase(Locale.ROOT)+" found.\nDocuments and reminders saved for "+name()+"\nwill appear here.";
        else message="No records match these filters.";
        TextView text=center(message,14,sub,400);box.addView(text,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,dp(46));bp.topMargin=dp(14);
        box.addView(noRecordsAtAll?button("Log Care",()->go.accept("Care")):button("Clear filters",true,clearFilters),bp);
        return box;
    }
    private static final String[][] SCHEDULE={{"Breakfast","8:00 AM","Feeding"},{"Vitamins","12:00 PM","Medication"},
            {"Playtime","5:00 PM","Playtime"},{"Dinner","7:00 PM","Feeding"}};
    protected View scheduleRow(String label,String time,String kind,String detail,boolean complete,Runnable onClick){
        LinearLayout r=row();r.setBackground(shape());pad(r,14,8);r.setOnClickListener(v->onClick.run());
        LinearLayout.LayoutParams iconParams=new LinearLayout.LayoutParams(dp(40),dp(40));iconParams.rightMargin=dp(14);
        r.addView(icon(kind,36),iconParams);
        LinearLayout texts=col();texts.addView(text(time,12,sub));texts.addView(text(label,16,ink,700));texts.addView(text(detail,12,sub));
        r.addView(texts,new LinearLayout.LayoutParams(0,-2,1));FrameLayout status=new FrameLayout(a);
        GradientDrawable circle=new GradientDrawable();circle.setShape(GradientDrawable.OVAL);
        circle.setColor(complete?mint:Color.TRANSPARENT);if(!complete)circle.setStroke(dp(2),outline);
        status.setBackground(circle);if(complete)status.addView(icon("Check",22,color("#264439")),new FrameLayout.LayoutParams(-1,-1));
        r.addView(status,new LinearLayout.LayoutParams(dp(27),dp(27)));return r;
    }
    protected void reminders(){header("Reminders","Never miss a moment\nof their care.","More","Plus",()->addReminder.run(),30,false);
        String filter=prefs.getString("ui:reminder-filter","All");
        View filters=chips(Arrays.asList("All","Medication","Feeding","Others"),value->goFilteredReminders(value));
        add(filters,38,18);drawTypeSelection((ViewGroup)filters,filter);
        sectionLabel("Today · Thu, Sep 25",10);
        for(int i=0;i<SCHEDULE.length;i++){String[] task=SCHEDULE[i];String label=task[0],time=task[1],kind=task[2];
            if(filter.equals("All")||filter.equals(kind)||(filter.equals("Others")&&kind.equals("Playtime"))){
                String amount=i==1?"1 tablet":i==2?"20 mins":"1/2 cup kibble";
                add(scheduleRow(label,time,kind,amount+" · "+name(),i==0,()->go.accept("Quick Log:"+kind)),73,5);}}
        gap(16);sectionLabel("Tomorrow · Fri, Sep 26",10);
        if(filter.equals("All")||filter.equals("Medication"))
            add(scheduleRow("Medication","8:00 AM","Medication","1 tablet · Luna (demo)",false,()->go.accept("Quick Log:Medication")),73,5);
        if(filter.equals("All")||filter.equals("Others"))
            add(scheduleRow("Vet Visit","6:00 PM","Vet Visit","Annual check-up · Bailey (demo)",false,()->addReminder.run()),73,5);
        demoLabel("Sample schedule");
        if(!reminders.isEmpty()){sectionLabel("Your reminders");for(JSONObject reminder:reminders)
            add(scheduleRow(reminder.optString("title"),reminder.optString("when"),"Care",reminder.optString("pet"),
                    reminder.optBoolean("done"),()->toggleReminder.accept(reminder)),73,5);}
    }
    protected void goFilteredReminders(String filter){prefs.edit().putString("ui:reminder-filter",filter).apply();go.accept("Reminders");}
    protected void calendar(){header("Care Calendar","See all of "+name()+"'s care at a glance.","More","Care",()->addReminder.run(),30,false);
        Calendar date=Calendar.getInstance();date.set(2026,Calendar.SEPTEMBER,25,12,0,0);
        LinearLayout calendar=col();add(calendar);LinearLayout scheduleBox=col();add(scheduleBox);
        Runnable[] render={null};render[0]=()->renderCalendar(date,calendar,scheduleBox,render[0]);
        render[0].run();gap(18);
        add(button("Add to Google Calendar",()->preview("This is a sample schedule. Google Calendar export is not connected.")),50,4);
        demoLabel("Sample schedule · dates are selectable");
    }
    private void renderCalendar(Calendar date,LinearLayout calendar,LinearLayout scheduleBox,Runnable render){
        calendar.removeAllViews();scheduleBox.removeAllViews();
        LinearLayout month=row();month.setBackground(shape());
        TextView label=center(new SimpleDateFormat("MMMM yyyy",Locale.US).format(date.getTime()),17,primary,700);
        month.addView(action("Back","Previous month",()->{date.add(Calendar.MONTH,-1);render.run();}),new LinearLayout.LayoutParams(dp(44),dp(44)));
        month.addView(label,new LinearLayout.LayoutParams(0,dp(44),1));
        month.addView(action("Chevron","Next month",()->{date.add(Calendar.MONTH,1);render.run();}),new LinearLayout.LayoutParams(dp(44),dp(44)));
        calendar.addView(month);
        LinearLayout weekdays=row();for(String day:new String[]{"Sun","Mon","Tue","Wed","Thu","Fri","Sat"})
            weekdays.addView(center(day,12,sub,400),new LinearLayout.LayoutParams(0,dp(42),1));calendar.addView(weekdays);
        Calendar start=(Calendar)date.clone();start.add(Calendar.DAY_OF_MONTH,-(start.get(Calendar.DAY_OF_WEEK)-Calendar.SUNDAY));
        for(int week=0;week<2;week++){LinearLayout r=row();for(int day=0;day<7;day++){
            Calendar cellDate=(Calendar)start.clone();cellDate.add(Calendar.DAY_OF_MONTH,week*7+day);
            boolean chosen=cellDate.get(Calendar.DAY_OF_YEAR)==date.get(Calendar.DAY_OF_YEAR)&&
                    cellDate.get(Calendar.YEAR)==date.get(Calendar.YEAR);
            LinearLayout cell=col();cell.setGravity(Gravity.CENTER);
            cell.setContentDescription(new SimpleDateFormat("MMMM d, yyyy",Locale.US).format(cellDate.getTime()));
            cell.setOnClickListener(v->{date.setTime(cellDate.getTime());render.run();});
            TextView number=center(String.valueOf(cellDate.get(Calendar.DAY_OF_MONTH)),15,chosen?color("#26192E"):ink,chosen?700:400);
            if(chosen)number.setBackground(shape(lavender,28,false));cell.addView(number,new LinearLayout.LayoutParams(dp(38),dp(38)));
            int[] colors={mint,yellow,pink,primary};View dot=new View(a);dot.setBackground(shape(colors[day%4],6,false));
            LinearLayout.LayoutParams dotParams=new LinearLayout.LayoutParams(dp(6),dp(6));dotParams.topMargin=dp(3);cell.addView(dot,dotParams);
            r.addView(cell,new LinearLayout.LayoutParams(0,dp(54),1));}calendar.addView(r);}
        TextView selected=center(new SimpleDateFormat("EEE, MMM d, yyyy",Locale.US).format(date.getTime()),16,ink,700);
        selected.setBackground(shape());selected.setGravity(Gravity.CENTER_VERTICAL);pad(selected,16,8);
        LinearLayout.LayoutParams selectedParams=new LinearLayout.LayoutParams(-1,dp(48));selectedParams.topMargin=dp(16);selectedParams.bottomMargin=dp(8);
        calendar.addView(selected,selectedParams);
        int[] railColors={mint,pink,yellow,yellow};
        for(int i=0;i<SCHEDULE.length;i++){String[] task=SCHEDULE[i];String kind=task[2];LinearLayout r=row();
            FrameLayout rail=new FrameLayout(a);View bar=new View(a);bar.setBackground(shape(railColors[i],2,false));
            rail.addView(bar,new FrameLayout.LayoutParams(dp(2),-1,Gravity.CENTER));
            View point=new View(a);point.setBackground(shape(railColors[i],12,false));
            rail.addView(point,new FrameLayout.LayoutParams(dp(12),dp(12),Gravity.CENTER));
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(dp(20),dp(76));rp.rightMargin=dp(8);r.addView(rail,rp);
            r.addView(text(task[1],11,sub),new LinearLayout.LayoutParams(dp(61),-2));
            String amount=i==2?"20 mins · "+name():i==1?"1 tablet · "+name():"1/2 cup · "+name();
            r.addView(scheduleRow(task[0],"",kind,amount,i==0,()->go.accept("Quick Log:"+kind)),new LinearLayout.LayoutParams(0,dp(68),1));
            scheduleBox.addView(r,new LinearLayout.LayoutParams(-1,dp(76)));}
    }
    // ---- 8.1 Generate Pet ID QR ----
    /** The pet card on the Pet ID screen. {@code qr} is null when no detail is chosen. */
    protected View idCard(Bitmap qr,int detailCount){LinearLayout card=col();card.setGravity(Gravity.CENTER);
        card.setBackground(shape(surface,24,true));pad(card,16,16);
        if(qrIncluded("Photo",true)){PetUi petUi=new PetUi(a);
            card.addView(petUi.portrait(pet.optString("photoUri",""),pet.optString("species",""),76,name()+"'s photo"),
                    new LinearLayout.LayoutParams(dp(76),dp(76)));}
        TextView petName=center(name(),23,ink,700);addCardText(card,petName,8);
        String age=PetRules.ageLabel(pet.optString("birthday"));
        String species=pet.optString("species","");
        card.addView(center(species+(age==null?"":" · "+age),13,sub,400));
        if(qr==null){addCardText(card,center("Choose at least one detail to make a QR.",13,sub,700),14);return card;}
        ImageView code=new ImageView(a);code.setImageBitmap(qr);code.setScaleType(ImageView.ScaleType.FIT_CENTER);
        code.setContentDescription("Pet ID QR code for "+name()+". Shows "+detailCount+(detailCount==1?" detail":" details")+" when scanned.");
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(200),dp(200));p.topMargin=dp(12);card.addView(code,p);
        addCardText(card,center("Scan with any phone camera",12,sub,700),8);
        return card;
    }
    private void addCardText(LinearLayout card,TextView value,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);card.addView(value,p);}
    private boolean qrIncluded(String label,boolean defaultValue){return prefs.getBoolean("privacy:"+label,defaultValue);}
    /** Each detail the QR can carry, in QR order: 11.3 privacy switch, QR label, value, switch default. */
    private String[][] petIdDetails(){
        String species=pet.optString("species","").trim(),breed=pet.optString("breed","").trim();
        String kind=species.isEmpty()?breed:breed.isEmpty()?species:species+" · "+breed;
        String age=PetRules.ageLabel(pet.optString("birthday"));
        String contactName=pet.optString("emergencyContactName","").trim(),relation=pet.optString("emergencyContactRelation","").trim();
        String contact=contactName.isEmpty()?"":relation.isEmpty()?contactName:contactName+" ("+relation+")";
        // The Emergency Contact switch covers two lines, so a scanner can show a Call button for the phone.
        return new String[][]{
                {"Pet Name",PetIdQr.NAME,name(),"true"},
                {"Species & Breed",PetIdQr.SPECIES,kind,"true"},
                {"Age / Birthday",PetIdQr.AGE,age==null?"":age,"false"},
                {"Owner Name",PetIdQr.OWNER_NAME,prefs.getString("profile:name",""),"true"},
                {"Owner Contact Number",PetIdQr.OWNER_PHONE,prefs.getString("profile:phone",""),"true"},
                {"Owner Email",PetIdQr.OWNER_EMAIL,prefs.getString("profile:email",""),"false"},
                {"Emergency Contact",PetIdQr.EMERGENCY_CONTACT,contact,"false"},
                {"Emergency Contact",PetIdQr.EMERGENCY_PHONE,pet.optString("emergencyContactPhone",""),"false"},
                {"Medical Information",PetIdQr.MEDICAL,pet.optString("medicalInfo",""),"true"},
                {"Veterinarian",PetIdQr.VET,PetRules.vetLine(Pet.fromJson(pet)),"true"}};
    }
    /** What goes in the QR: the details switched on in QR Information Privacy that have a value. */
    private List<PetIdQr.Field> petIdFields(){PetIdQr.Builder builder=new PetIdQr.Builder();
        for(String[] detail:petIdDetails())if(qrIncluded(detail[0],Boolean.parseBoolean(detail[3])))builder.add(detail[1],detail[2]);
        return builder.build();}
    private String qrPreviewText(){List<String> lines=new ArrayList<>();
        if(qrIncluded("Photo",true))lines.add("Pet photo: shown on screen, not stored in the QR");
        for(String[] detail:petIdDetails())if(qrIncluded(detail[0],Boolean.parseBoolean(detail[3]))){
            String value=PetIdQr.clean(detail[2]);lines.add(detail[1]+": "+(value.isEmpty()?"Not added, left out":value));}
        return lines.isEmpty()?"No information selected.":String.join("\n",lines);
    }
    private String petIdFileName(){String base=name().replaceAll("[^A-Za-z0-9]+","-").replaceAll("^-|-$","");
        return (base.isEmpty()?"pet":base)+"-pet-id.png";}
    /** "Make a QR for": one chip per pet, scrolling sideways when there are many. Tapping one switches the selected pet. */
    private void petIdPicker(){
        if(pets.size()<2||!(a instanceof PetIdQr.Host))return;
        PetIdQr.Host host=(PetIdQr.Host)a;
        add(text("Make a QR for",13,sub,700),-2,6);
        android.widget.HorizontalScrollView scroll=new android.widget.HorizontalScrollView(a);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout r=row();
        for(int i=0;i<pets.size();i++){final int index=i;JSONObject p=pets.get(i);boolean selected=p==pet;
            String label=p.optString("name","").trim().isEmpty()?"Pet "+(i+1):p.optString("name").trim();
            TextView chip=text(label,13,selected?color("#24192E"):ink,700);chip.setGravity(Gravity.CENTER);
            chip.setBackground(shape(selected?lavender:surface,24,true));pad(chip,16,0);chip.setMinHeight(dp(40));
            chip.setFocusable(true);chip.setContentDescription(label+(selected?", selected":", make a QR for "+label));
            chip.setOnClickListener(v->{if(!selected)host.showPetId(index);});
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-2,dp(40));cp.rightMargin=dp(8);r.addView(chip,cp);}
        scroll.addView(r);add(scroll,44,14);
    }
    protected void petId(){header("Pet ID QR","Anyone who scans this code with a phone camera\nsees the details below.","More");
        petIdPicker();
        List<PetIdQr.Field> fields=petIdFields();Bitmap code=null;
        if(!fields.isEmpty())try{code=QrImage.qr(PetIdQr.encode(fields),640);}
            catch(WriterException|IllegalArgumentException error){notice("Couldn't make the QR. Try turning off a long detail.");}
        add(idCard(code,fields.size()),-2,16);
        if(code!=null){final Bitmap qr=code;
            add(button("Share QR",()->ExportFiles.shareFile(a,petIdFileName(),"image/png",
                    QrImage.png(QrImage.tag(name(),qr)),name()+"'s Pet ID")),52,10);
            add(button("Save image",true,()->{if(a instanceof ExportFiles.Host)
                    ((ExportFiles.Host)a).saveAs(petIdFileName(),"image/png",QrImage.png(QrImage.tag(name(),qr)));}),52,18);}
        sectionLabel("In this QR",8);
        List<String> lines=new ArrayList<>();for(PetIdQr.Field field:fields)lines.add(field.toString());
        add(text(lines.isEmpty()?"No information selected.":String.join("\n",lines),14,ink),-2,10);
        add(text("The details are stored in the code itself, not online. After changing them, share or print the QR again.",13,sub),-2,14);
        add(button("Choose information",true,()->go.accept("QR Privacy")),52,10);
        add(button("Scan a Pet ID",true,()->go.accept("Scan Pet ID")),52);
    }
    // ---- 8.2 Scan Pet ID QR ----
    protected void scanPetId(){
        PetIdQr.Host host=a instanceof PetIdQr.Host?(PetIdQr.Host)a:null;
        String scanned=host==null?null:host.lastScannedPetId();
        Runnable openCamera=()->{if(host!=null)host.scanPetId();else notice("Scanning isn't available here.");};
        if(scanned==null){header("Scan Pet ID","Point your camera at a Purrfolio Pet ID\nto see what its owner chose to share.","More");
            add(button("Open camera",openCamera),52,12);
            add(text("Purrfolio uses the camera only while scanning. Scanned details are not saved.",13,sub),-2);return;}
        List<PetIdQr.Field> fields=PetIdQr.decode(scanned);
        if(fields==null){header("Scan Pet ID","This QR code isn't a Purrfolio Pet ID.","More");
            LinearLayout box=col();box.setBackground(shape());pad(box,16,14);
            box.addView(text("What the code says",16,primary,700));
            TextView raw=text(scanned.length()>500?scanned.substring(0,500)+"…":scanned,13,ink);raw.setTextIsSelectable(true);
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.topMargin=dp(8);box.addView(raw,rp);
            add(box,-2,18);add(button("Scan again",openCamera),52);return;}
        String petName=PetIdQr.value(fields,PetIdQr.NAME);
        header("Scanned Pet ID","Details shared by the pet's owner.","More");
        LinearLayout card=col();card.setBackground(shape(surface,24,true));pad(card,18,16);
        if(petName!=null)card.addView(center(petName,23,ink,700));
        for(PetIdQr.Field field:fields){if(field.label.equals(PetIdQr.NAME))continue;
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(12);
            card.addView(text(field.label,12,sub,700),lp);
            TextView value=text(field.value,15,ink);value.setTextIsSelectable(true);
            LinearLayout.LayoutParams vp=new LinearLayout.LayoutParams(-1,-2);vp.topMargin=dp(4);card.addView(value,vp);}
        if(fields.isEmpty())card.addView(center("The owner didn't share any details.",14,sub,400));
        add(card,-2,16);
        String phone=PetIdQr.value(fields,PetIdQr.OWNER_PHONE),email=PetIdQr.value(fields,PetIdQr.OWNER_EMAIL);
        String about="About "+(petName==null?"your pet":petName);
        if(phone!=null)add(button("Call owner",()->openOwnerApp(new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",phone,null)),
                "No phone app is available on this device.")),52,10);
        if(email!=null)add(button("Email owner",phone!=null,()->openOwnerApp(new Intent(Intent.ACTION_SENDTO,Uri.fromParts("mailto",email,null))
                .putExtra(Intent.EXTRA_SUBJECT,about),"No email app is available on this device.")),52,10);
        String emergencyPhone=PetIdQr.value(fields,PetIdQr.EMERGENCY_PHONE);
        if(emergencyPhone!=null)add(button("Call emergency contact",phone!=null||email!=null,
                ()->openOwnerApp(new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",emergencyPhone,null)),
                        "No phone app is available on this device.")),52,10);
        add(button("Scan another",true,openCamera),52);
    }
    private void openOwnerApp(Intent intent,String missing){try{a.startActivity(intent);}catch(ActivityNotFoundException error){notice(missing);}}
    protected void emergency(){header("Emergency Mode","Quick access when it matters.","More","Lock",
            ()->preview("All emergency information stays stored on this device. Nothing is transmitted, shared, or synced automatically."),30,false);
        String medical=pet.optString("medicalInfo").trim();
        String vetClinic=pet.optString("vetClinic").trim(),vetPhone=pet.optString("vetPhone").trim();
        String contactName=pet.optString("emergencyContactName").trim(),contactRelation=pet.optString("emergencyContactRelation").trim(),
                contactPhone=pet.optString("emergencyContactPhone").trim();
        LinearLayout card=row();card.setBackground(shape(night?color("#302026"):color("#FBE5EA"),20,true));pad(card,14,14);
        LinearLayout.LayoutParams photoParams=new LinearLayout.LayoutParams(dp(102),dp(102));photoParams.rightMargin=dp(14);
        FrameLayout photo=portrait(R.drawable.pdf_mochi,102,coral);
        String photoUri=pet.optString("photoUri","").trim();
        if(!photoUri.isEmpty())try{((ImageView)photo.getChildAt(0)).setImageURI(Uri.parse(photoUri));}catch(Exception ignored){}
        card.addView(photo,photoParams);
        LinearLayout copy=col();copy.addView(heading(name(),26));copy.addView(text(emergencyAgeLabel(),13,sub));
        card.addView(copy,new LinearLayout.LayoutParams(0,-2,1));add(card,142,12);
        add(infoRow("Medical","Medical Information",medical.isEmpty()?"No medical information added yet":medical,"Chevron",coral,
                ()->go.accept("Edit Pet Profile")),68,6);
        String vetDetail=vetClinic.isEmpty()?"No veterinarian added yet":vetClinic+(vetPhone.isEmpty()?"":" · call");
        add(infoRow("Vet Visit","Veterinarian",vetDetail,"Phone",coral,()->{
            if(!vetPhone.isEmpty())dial(vetPhone);else preview("No veterinary phone number saved yet. Add one from Edit Pet Profile.");}),68,6);
        String contactDetail=contactName.isEmpty()?"No emergency contact added yet"
                :contactName+(contactRelation.isEmpty()?"":" ("+contactRelation+")")+(contactPhone.isEmpty()?"":" · call");
        add(infoRow("Phone","Emergency Contact",contactDetail,"Phone",coral,()->{
            if(!contactPhone.isEmpty())dial(contactPhone);else preview("No emergency contact phone number saved yet. Add one from Edit Pet Profile.");}),68,6);
        List<Caregiver> caregivers=CaregiverRepository.inPreferences(prefs).forPet(pet.optString("id"));
        List<String> circle=new ArrayList<>();for(Caregiver caregiver:caregivers)circle.add(caregiver.contact);
        add(infoRow("Pets","Care Circle",circle.isEmpty()?"No caregivers yet":String.join(", ",circle),"Chevron",coral,
                ()->go.accept("Care Circle")),68,6);
        add(infoRow("Document","Pet Passport","View and share full summary","Chevron",coral,()->go.accept("Pet Passport")),68,20);
        add(button("Share Emergency Info",false,color("#FF8298"),()->confirmShareEmergency(Pet.fromJson(pet))),52);
    }
    /** "Cat · 2 years old", or just the species when the birthday is missing or invalid. */
    private String emergencyAgeLabel(){String species=pet.optString("species","Pet");
        String age=PetRules.ageLabel(pet.optString("birthday"));return age==null?species:species+" · "+age;}
    /** Health and contact info leaving the app, so list exactly what will be sent before sharing it. */
    private void confirmShareEmergency(Pet emergencyPet){
        StringBuilder message=new StringBuilder("This opens your share sheet with:\n\n");
        message.append("• Name: ").append(EmergencySummary.name(emergencyPet)).append('\n');
        for(EmergencySummary.Line line:EmergencySummary.lines(emergencyPet))
            message.append("• ").append(line.label).append(": ").append(line.value).append('\n');
        message.append("\nPurrfolio doesn't upload anything. Share only with people you trust.");
        new AlertDialog.Builder(a).setTitle("Share emergency info for "+name()+"?").setMessage(message.toString())
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Share",(d,w)->shareEmergencyInfo(emergencyPet)).show();
    }
    private void shareEmergencyInfo(Pet emergencyPet){
        Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT,"Emergency info: "+EmergencySummary.name(emergencyPet))
                .putExtra(Intent.EXTRA_TEXT,EmergencySummary.toText(emergencyPet));
        try{a.startActivity(Intent.createChooser(send,"Share emergency info"));}
        catch(ActivityNotFoundException error){notice("No app is available to share with on this device.");}
    }
    private void dial(String phone){
        try{a.startActivity(new Intent(Intent.ACTION_DIAL,Uri.parse("tel:"+phone.replaceAll("[^0-9+]",""))));}
        catch(ActivityNotFoundException error){preview("No dialer app is available on this device.");}
    }
    private boolean internetAvailable(){
        ConnectivityManager manager=(ConnectivityManager)a.getSystemService(Context.CONNECTIVITY_SERVICE);
        if(manager==null)return false;
        Network network=manager.getActiveNetwork();
        NetworkCapabilities capabilities=network==null?null:manager.getNetworkCapabilities(network);
        return capabilities!=null&&capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }
    protected void offline(){header("Offline & Sync","Your care records on this device.","More");
        boolean online=internetAvailable();
        LinearLayout status=row();status.setBackground(shape());pad(status,16,14);
        LinearLayout.LayoutParams iconParams=new LinearLayout.LayoutParams(dp(36),dp(36));iconParams.rightMargin=dp(14);
        status.addView(icon(online?"Wifi":"WifiOff",32,online?mint:sub),iconParams);
        LinearLayout statusText=col();statusText.addView(text(online?"Internet available":"No internet connection",16,ink,700));
        statusText.addView(text("Connection checked when this page opened",12,sub));
        status.addView(statusText);add(status,-2,16);

        add(text("Care logs are saved on this device first, so you can log care without internet.",14,sub),-2,16);
        backupCard(online);
        String petId=pet.optString("id","");
        List<PetRecord> local=RecordSearch.filter(RecordSearch.fromCareLogs(logs),petId,null,
                RecordSearch.DateRange.ALL,"");
        sectionLabel("Saved care for "+name()+" ("+local.size()+")",8);
        if(local.isEmpty()){
            LinearLayout empty=col();empty.setBackground(shape());pad(empty,16,16);
            empty.addView(text("No care logs saved yet",16,ink,700));
            LinearLayout.LayoutParams detail=new LinearLayout.LayoutParams(-1,-2);detail.topMargin=dp(5);
            empty.addView(text("Log a feeding, medication, or other activity to see it here.",13,sub),detail);
            add(empty,-2,16);
        }else{
            for(int i=0;i<Math.min(local.size(),5);i++)add(recordRow(local.get(i)),-2,5);
            if(local.size()>5)add(text("Showing the 5 most recent care logs",12,sub),-2,12);
        }
        add(button(local.isEmpty()?"Log care":"View care history",
                ()->go.accept(local.isEmpty()?"Care":"Care History")),52,10);
        if(!local.isEmpty())add(button("Browse and export records",true,()->go.accept("Browse Records")),52);
    }
    // ---- 10.1 cloud sync status (CareBackup: upload, queued edits/deletes, and download) ----
    private Runnable backupObserver;
    private void backupCard(boolean online){
        CareBackup backup=CareBackup.get();
        // Opening this screen while online checks for logs synced from other devices; restore() itself
        // is throttled, so the redraw this triggers won't start another download right away.
        if(online)backup.restore();
        if(backupObserver==null){
            // Redraw when sync state changes (a run starts/ends, or a restore lands); stop once this screen is replaced.
            String shown=activeScreen;boolean[] gone={false};
            backupObserver=()->{if(!gone[0]&&shown.equals(activeScreen))go.accept(shown);};
            backup.observe(backupObserver);
            body.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                @Override public void onViewAttachedToWindow(View v){}
                @Override public void onViewDetachedFromWindow(View v){gone[0]=true;backup.unobserve(backupObserver);}});
        }
        LinearLayout card=col();card.setBackground(shape());pad(card,16,14);
        card.addView(text("Cloud sync",16,ink,700));
        int pending=backup.pending(),skipped=backup.skipped();
        String state;
        if(!CareBackup.signedIn())state="Sign in to sync care logs with your account. Until then they stay on this phone.";
        else if(backup.running())state="Syncing "+pending+" care log"+(pending==1?"":"s")+"…";
        else if(pending>0)state=pending+" care log"+(pending==1?"":"s")+" waiting to sync"
                +(online?".":". They'll sync when you're online.");
        else state="Everything is synced.";
        LinearLayout.LayoutParams line=new LinearLayout.LayoutParams(-1,-2);line.topMargin=dp(5);
        card.addView(text(state,13,sub),line);
        long last=Math.max(backup.lastBackupAt(),backup.lastRestoreAt());
        card.addView(text(last>0?"Last synced "+new SimpleDateFormat("MMM d, h:mm a",Locale.US).format(new java.util.Date(last)):"Not synced yet",12,sub),line);
        if(skipped>0)card.addView(text(skipped+" care log"+(skipped==1?" is":"s are")+" missing details the cloud needs and stay"
                +(skipped==1?"s":"")+" on this phone only.",12,sub),line);
        if(backup.lastProblem()!=null)card.addView(text(backup.lastProblem(),12,coral),line);
        card.addView(text("Edits and deletes sync too, and care logs from your other devices come down here.",12,sub),line);
        add(card,-2,10);
        if(CareBackup.signedIn()&&!backup.running()){
            if(online)add(button("Sync now",()->backup.syncNow()),52,24);
            else add(text("Connect to the internet to sync.",13,sub),-2,24);
        }else gap(14);
    }
    private static final class ActivityEntry {
        final String title,detail,by,kind,type;final boolean yesterday;
        ActivityEntry(String title,String detail,String by,String kind,String type,boolean yesterday){
            this.title=title;this.detail=detail;this.by=by;this.kind=kind;this.type=type;this.yesterday=yesterday;}
    }
    // ---- 11.2 Care Circle Activity Log (live, Firestore pets/{petId}/activity) ----
    private Runnable activityObserver;
    private static final String ACTIVITY_FILTER_KEY="ui:activity-filter";
    protected void activityLog(){
        if(CareCircleRepository.uid().isEmpty()){sampleActivityLog();return;}
        String petId=pet.optString("id");
        CareCircleRepository circleRepo=CareCircleRepository.get();ActivityRepository log=ActivityRepository.get();
        // Start the listeners before observing them, so starting one doesn't redraw this screen while it is being built.
        circleRepo.watch(petId);
        boolean canView=circleRepo.status()==CareCircleRepository.Status.READY&&circleRepo.can(CareAccess.VIEW);
        if(canView)log.watch(petId);
        if(activityObserver==null){
            String shown=activeScreen;boolean[] gone={false};
            activityObserver=()->{if(!gone[0]&&shown.equals(activeScreen))go.accept(shown);};
            circleRepo.observe(activityObserver);log.observe(activityObserver);
            body.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                @Override public void onViewAttachedToWindow(View v){}
                @Override public void onViewDetachedFromWindow(View v){gone[0]=true;
                    circleRepo.unobserve(activityObserver);log.unobserve(activityObserver);}});
        }
        header("Care Circle Activity Log","Who did what for "+name()+", and when.","Care Circle");
        Runnable retry=()->{circleRepo.stop();log.stop();go.accept(activeScreen);};
        switch(circleRepo.status()){
            case SIGNED_OUT:case LOADING:add(center("Loading activity…"),-2,20);return;
            case NOT_SHARED:case UNCONFIRMED:
                add(center(name()+" isn't shared yet. Activity is recorded once you share "+name()+" in Care Circle."),-2,16);
                add(button("Go to Care Circle",()->go.accept("Care Circle")),52);return;
            case NO_ACCESS:add(center("You don't have access to "+name()+" anymore."),-2,16);return;
            case ERROR:add(center("Couldn't load the activity log. Check your connection."),-2,16);
                add(button("Try again",retry),52);return;
            default:break;
        }
        String noPermission="The owner hasn't let you view "+name()+"'s records, so you can't see this log.";
        if(!canView){add(center(noPermission),-2,16);return;}
        switch(log.status()){
            case DENIED:add(center(noPermission),-2,16);return;
            case ERROR:add(center("Couldn't load the activity log. Check your connection."),-2,16);
                add(button("Try again",retry),52);return;
            case READY:break;
            default:add(center("Loading activity…"),-2,20);return;
        }
        String saved=prefs.getString(ACTIVITY_FILTER_KEY,ActivityLog.ALL);
        String filter=ActivityLog.FILTERS.contains(saved)?saved:ActivityLog.ALL;
        TextView chooseFilter=button(filter,true,()->new AlertDialog.Builder(a).setTitle("Filter activities")
                .setItems(ActivityLog.FILTERS.toArray(new String[0]),(dialog,index)->{
                    prefs.edit().putString(ACTIVITY_FILTER_KEY,ActivityLog.FILTERS.get(index)).apply();
                    go.accept(activeScreen);}).show());
        chooseFilter.setContentDescription("Showing "+filter+". Change filter");
        add(chooseFilter,48,16);
        List<ActivityLog.Entry> all=log.entries();
        List<ActivityLog.Entry> matching=ActivityLog.filter(all,filter);
        if(matching.isEmpty()){
            add(center(all.isEmpty()?"No activity yet. Changes to "+name()+"'s care circle, reminders, care logs, documents and profile appear here."
                    :"No "+filter.toLowerCase(Locale.ROOT)+" activity yet."),-2,16);
            return;
        }
        java.util.TimeZone zone=java.util.TimeZone.getDefault();String me=CareCircleRepository.uid();
        for(Map.Entry<String,List<ActivityLog.Entry>> day:ActivityLog.byDay(matching,System.currentTimeMillis(),zone).entrySet()){
            sectionLabel(day.getKey(),8);
            for(ActivityLog.Entry e:day.getValue()){
                LinearLayout r=row();r.setBackground(shape());pad(r,12,9);
                LinearLayout.LayoutParams iconParams=new LinearLayout.LayoutParams(dp(34),dp(38));iconParams.rightMargin=dp(12);
                r.addView(icon(ActivityLog.iconFor(e.category()),30),iconParams);
                LinearLayout copy=col();copy.addView(text(e.action,14,ink,700));
                String time=ActivityLog.timeLabel(e.timestamp,zone);
                copy.addView(text(time+(e.detail.isEmpty()?"":" · "+e.detail)+"\nby "+e.by(me),12,sub));
                r.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
                r.setContentDescription(e.action+(e.detail.isEmpty()?"":", "+e.detail)+", by "+e.by(me)+", "+day.getKey()+" at "+time);
                add(r,-2,5);
            }
        }
        if(all.size()>=ActivityRepository.LIMIT)
            add(text("Showing the "+ActivityRepository.LIMIT+" most recent entries.",12,sub),-2,12);
    }
    /** Signed out: the original sample screen, clearly labeled. */
    private void sampleActivityLog(){header("Care Circle Activity Log","Sign in to see who did what and when.","Care Circle");
        List<String> filters=Arrays.asList("All Activities","Care Logs","Documents","Reminders","Profile");
        String[] selected={"All Activities"};TextView chooseFilter=button(selected[0],true,()->{});add(chooseFilter,48,16);
        LinearLayout results=col();add(results);
        List<ActivityEntry> entries=Arrays.asList(
                new ActivityEntry("Logged Feeding","8:00 AM · 1/2 cup kibble","Mom","Feeding","Care Logs",false),
                new ActivityEntry("Logged Medication","12:00 PM · 1 tablet","You","Medication","Care Logs",false),
                new ActivityEntry("Added Document","2:15 PM · Vet Receipt","Ate","Document","Documents",false),
                new ActivityEntry("Updated Reminder","6:30 PM · Changed time","Jam","Bell","Reminders",true),
                new ActivityEntry("Added Care Log","5:00 PM · Playtime","Ate","Playtime","Care Logs",true),
                new ActivityEntry("Edited Pet Profile","10:20 AM · Updated weight","You","Cat","Profile",true));
        Runnable draw=()->drawActivityLog(results,entries,selected[0]);
        chooseFilter.setOnClickListener(v->new AlertDialog.Builder(a).setTitle("Filter activities")
                .setItems(filters.toArray(new String[0]),(dialog,index)->{
                    selected[0]=filters.get(index);chooseFilter.setText(selected[0]);draw.run();}).show());
        draw.run();demoLabel("Sample caregiver activity");
    }
    private void drawActivityLog(LinearLayout results,List<ActivityEntry> entries,String selected){
        results.removeAllViews();for(boolean yesterday:new boolean[]{false,true}){
            List<ActivityEntry> matching=new ArrayList<>();
            for(ActivityEntry e:entries)if(e.yesterday==yesterday&&
                    (selected.equals("All Activities")||e.type.equals(selected)))matching.add(e);
            if(matching.isEmpty())continue;
            LinearLayout.LayoutParams title=new LinearLayout.LayoutParams(-1,dp(38));title.topMargin=dp(yesterday?12:0);
            results.addView(section(yesterday?"Yesterday · Wed, Sep 24, 2026":"Today · Thu, Sep 25, 2026"),title);
            for(ActivityEntry entry:matching){LinearLayout r=row();r.setBackground(shape());pad(r,12,9);
                r.setOnClickListener(v->preview("Sample caregiver activity. Live attribution requires shared accounts."));
                LinearLayout.LayoutParams iconParams=new LinearLayout.LayoutParams(dp(34),dp(38));iconParams.rightMargin=dp(12);
                r.addView(icon(entry.kind,30),iconParams);
                LinearLayout copy=col();copy.addView(text(entry.title,14,ink,700));
                copy.addView(text(entry.detail+"\nby "+entry.by,12,sub));r.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
                int image=R.drawable.pdf_owner;for(int i=0;i<CAREGIVERS.length;i++)
                    if(CAREGIVERS[i][0].equals(entry.by)){image=CAREGIVER_IMAGES[i];break;}
                LinearLayout.LayoutParams portraitParams=new LinearLayout.LayoutParams(dp(38),dp(38));portraitParams.rightMargin=dp(10);
                r.addView(portrait(image,38),portraitParams);r.addView(icon("More",20));
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(78));p.bottomMargin=dp(5);results.addView(r,p);}
        }
    }
    protected void privacy(){header("QR Information Privacy","Choose what your pet's ID QR shows.","Pet ID QR");
        LinearLayout preview=col();preview.setBackground(shape());pad(preview,16,14);
        preview.addView(text("Selected information",16,primary,700));
        TextView previewContent=text(qrPreviewText(),13,ink);
        LinearLayout.LayoutParams previewParams=new LinearLayout.LayoutParams(-1,-2);previewParams.topMargin=dp(8);
        preview.addView(previewContent,previewParams);add(preview,-2,18);
        sectionLabel("Pet identity",8);
        String[][] identity={{"Pets","Pet Name","true"},{"Photo","Photo","true"},{"Cat","Species & Breed","true"}};
        for(String[] item:identity)add(toggleRow(item[0],item[1],null,Boolean.parseBoolean(item[2]),
                "privacy:"+item[1],true,checked->previewContent.setText(qrPreviewText())),52,4);
        sectionLabel("Optional details",8);
        String[][] optional={{"Care","Age / Birthday","false"},{"Person","Owner Name","true"},{"Phone","Owner Contact Number","true"},
                {"Mail","Owner Email","false"},{"Emergency","Emergency Contact","false"},
                {"Medical","Medical Information","true"},{"Vet Visit","Veterinarian","true"}};
        for(String[] item:optional)add(toggleRow(item[0],item[1],null,Boolean.parseBoolean(item[2]),
                "privacy:"+item[1],true,checked->previewContent.setText(qrPreviewText())),52,4);
        add(text("Saved on this device. Anyone who scans the QR can read the details you turn on.",13,sub),-2,16);
        add(button("View Pet ID QR",true,()->go.accept("Pet ID QR")),52);
    }
    protected void more(){FrameLayout brandHeader=new FrameLayout(a);
        brandHeader.addView(action("Back","Back",()->goBack.run()),
                new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.START|Gravity.CENTER_VERTICAL));
        ImageView logo=new ImageView(a);logo.setImageResource(R.drawable.purrfolio_wordmark_alpha);
        logo.setColorFilter(primary,PorterDuff.Mode.SRC_IN);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setContentDescription("PURRFOLIO logo");brandHeader.addView(logo,new FrameLayout.LayoutParams(dp(190),dp(48),Gravity.CENTER));
        add(brandHeader,64,12);
        String[] labels={"Account","Care & Routines","Care Circle","Records & Safety"};
        String[][][] groups={
            {{"Person","My Profile","Profile"}},
            {{"Bell","Reminders","Reminders"},{"Care","Care Calendar","Calendar"},
                {"Wave","Sound Event Journal","Sound Journal"},{"Notes","Care History","Care History"}},
            {{"Pets","Care Circle","Care Circle"},{"Link","Sitter Mode","Sitter Mode"},
                {"Lock","Care Circle Access","Care Circle Access"},{"Notes","Activity Log","Activity Log"}},
            {{"Document","Pet Records","Records"},{"Search","Search Records","Browse Records"},
                {"QR","Pet ID QR","Pet ID QR"},{"QR","Scan Pet ID","Scan Pet ID"},{"Emergency","Emergency Mode","Emergency"},
                {"Cloud","Offline & Sync","Offline & Sync"},{"Lock","QR Information Privacy","QR Privacy"}}
        };
        for(int group=0;group<groups.length;group++){add(text(labels[group],13,sub,700),20,6);
            LinearLayout list=col();list.setBackground(shape(surface,18,true));pad(list,0,3);
            String[][] items=groups[group];for(int i=0;i<items.length;i++){String[] item=items[i];
                View view=infoRow(item[0],item[1],()->go.accept(item[2]));view.setBackground(null);
                list.addView(view,new LinearLayout.LayoutParams(-1,dp(54)));
                if(i<items.length-1){View divider=new View(a);divider.setBackgroundColor(outline);
                    LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(1));p.leftMargin=dp(57);p.rightMargin=dp(12);
                    list.addView(divider,p);}}
            add(list,-2,group<groups.length-1?12:0);}
    }
}
