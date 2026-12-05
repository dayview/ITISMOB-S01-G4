package com.purrfolio.mco1;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.PorterDuff;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.auth.FirebaseUser;
import com.purrfolio.mco1.databinding.*;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;

/** Coordinates screen navigation, local state, and XML-backed screen controllers. */
public class MainActivity extends AppCompatActivity implements ExportFiles.Host, PetIdQr.Host {
    private static final class SafeJson extends JSONObject {
        SafeJson() { super(); }
        SafeJson(String source) { super(); try { JSONObject parsed=new JSONObject(source);
            java.util.Iterator<String> keys=parsed.keys();while(keys.hasNext()){String key=keys.next();put(key,parsed.opt(key));}
        } catch(JSONException error){throw new IllegalStateException(error);} }
        @Override public SafeJson put(String key,Object value) {
            try { super.put(key,value);return this; } catch(JSONException error){throw new IllegalStateException(error);}
        }
    }
    private static JSONObject put(JSONObject object,String key,Object value){try{return object.put(key,value);}
        catch(JSONException error){throw new IllegalStateException(error);}}
    private String screen="Welcome",pendingCareCategory="Feeding",pendingCareContext="";
    private final ArrayDeque<String> screenHistory=new ArrayDeque<>();
    private int petIndex;
    private SharedPreferences preferences;
    /** Debug builds only: --es preview_role Sitter shows Care Circle as that role. Never saved. */
    private String previewRole;
    private final List<JSONObject> pets=new ArrayList<>(),logs=new ArrayList<>(),reminders=new ArrayList<>();
    /** The pet whose Shared Pet hub is open, or null when viewing a local pet. Not in pets: it's someone else's. */
    private SharedPet sharedPet;
    /** Cached result of the last CareCircleRepository.loadSharedWithMe() call, shown on My Pets. */
    private List<SharedPet> sharedPets=new ArrayList<>();
    private boolean night;
    private MediaRecorder recorder;
    private File recordingFile;
    private long recordingStartedAt;
    private MediaPlayer player;
    /** What the user has typed into the Add / Edit pet form. Kept here so it survives the photo picker and rotation. */
    private PetDraft petDraft;
    private Runnable formBackHandler;
    private static final List<String> PET_FORM_SCREENS=Arrays.asList("Add Your Pet","Edit Pet Profile");
    // ---- 4.3 Conversational Care Capture: TTS asks for whatever CareCapture couldn't parse, then re-listens ----
    private TextToSpeech tts;
    private boolean ttsReady;
    private CareCapture.Draft voiceDraft;
    private String voicePendingField;
    private int voiceFollowUps;
    private final ActivityResultLauncher<Intent> speechResult=registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),result->{
                ArrayList<String> words=result.getData()==null?null:result.getData().getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                String heard=(words!=null&&!words.isEmpty())?words.get(0):null;
                if(voicePendingField!=null)onVoiceFollowUpAnswer(heard);
                else if(heard!=null)captureVoice(heard);
                else note("No speech was recognized.");
            });
    private final ActivityResultLauncher<String> audioPermission=registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),granted->{
                if(granted)startSoundRecording();else note("Microphone permission is needed to record audio.");
            });
    private final ActivityResultLauncher<PickVisualMediaRequest> petPhotoPicker=registerForActivityResult(
            new ActivityResultContracts.PickVisualMedia(),uri->{if(uri!=null)onPetPhotoPicked(uri);});
    // ---- 5.1 Paperless Inbox: the add form asks for a file, this hands the answer back to it ----
    private PaperlessInboxScreen paperless;
    private final ActivityResultLauncher<String[]> documentPicker=registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),uri->{if(uri!=null&&paperless!=null)paperless.onFilePicked(uri);});
    // "Take photo" on that form: a temp file in cache/camera, exposed to the camera app via FileProvider.
    // zxing-android-embedded merges the CAMERA permission into the manifest, and once an app declares it,
    // the system camera activity refuses to run until the permission is actually granted, so it is asked here.
    private File pendingCaptureFile;
    private final ActivityResultLauncher<String> cameraPermission=registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),granted->{
                if(granted)launchCamera();
                else note("Camera permission is needed to take a photo. You can still choose a file.");
            });
    private final ActivityResultLauncher<Uri> cameraCapture=registerForActivityResult(
            new ActivityResultContracts.TakePicture(),success->{
                File file=pendingCaptureFile;
                if(!success){if(file!=null)file.delete();pendingCaptureFile=null;return;}
                if(paperless!=null&&file!=null)paperless.onFilePicked(DocumentFileStore.captureUri(this,file));
            });
    private void launchCamera(){
        File file=DocumentFileStore.newCaptureFile(this);
        if(file==null){note("Couldn't open the camera.");return;}
        Uri uri=DocumentFileStore.captureUri(this,file);
        try{cameraCapture.launch(uri);}
        catch(android.content.ActivityNotFoundException error){file.delete();note("This device has no camera app.");return;}
        File previous=pendingCaptureFile;pendingCaptureFile=file;
        if(previous!=null)previous.delete();
    }
    private void discardPendingCapture(){
        if(pendingCaptureFile!=null){pendingCaptureFile.delete();pendingCaptureFile=null;}
    }

    // ---- 5.5 Export: system "Save as" screen (no storage permission needed) ----
    private byte[] pendingExport;
    private final ActivityResultLauncher<Intent> exportSaver=registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),result->{
                byte[] bytes=pendingExport;pendingExport=null;
                Uri uri=result.getData()==null?null:result.getData().getData();
                if(result.getResultCode()!=RESULT_OK||uri==null||bytes==null)return;
                try(java.io.OutputStream out=getContentResolver().openOutputStream(uri)){
                    if(out==null)throw new java.io.IOException("No output stream");
                    out.write(bytes);note("Saved to your device.");
                }catch(java.io.IOException|SecurityException error){note("Couldn't save the file. Please try again.");}
            });
    @Override public void saveAs(String fileName,String mimeType,byte[] bytes){
        pendingExport=bytes;
        Intent create=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(mimeType).putExtra(Intent.EXTRA_TITLE,fileName);
        try{exportSaver.launch(create);}
        catch(android.content.ActivityNotFoundException error){pendingExport=null;note("This device has no app for saving files.");}
    }

    // ---- 8.2 Scan Pet ID QR: ZXing's camera screen; the result is kept in memory only ----
    private String lastScannedPetId;
    private final ActivityResultLauncher<com.journeyapps.barcodescanner.ScanOptions> petIdScanner=registerForActivityResult(
            new com.journeyapps.barcodescanner.ScanContract(),result->{
                if(result.getContents()==null)return; // cancelled, or camera permission refused
                lastScannedPetId=result.getContents();render("Scan Pet ID");
            });
    @Override public void scanPetId(){
        com.journeyapps.barcodescanner.ScanOptions options=new com.journeyapps.barcodescanner.ScanOptions()
                .setDesiredBarcodeFormats(com.journeyapps.barcodescanner.ScanOptions.QR_CODE)
                .setPrompt("Point the camera at a Purrfolio Pet ID").setBeepEnabled(false).setOrientationLocked(false);
        try{petIdScanner.launch(options);}
        catch(android.content.ActivityNotFoundException error){note("This device can't open the camera scanner.");}
    }
    @Override public String lastScannedPetId(){return lastScannedPetId;}
    // 8.1: the pet picker on Pet ID QR switches the selected pet, the same as choosing it in the pets list.
    @Override public void showPetId(int index){if(index<0||index>=pets.size())return;petIndex=index;render("Pet ID QR");}

    // ---- User Management (Firebase Auth + Firestore users/{uid}) ----
    private AuthRepository auth;
    private UserRepository users;
    private boolean accountBusy;
    /** Firestore field → profile:* key read by the Profile and Personal Information screens. */
    private static final Map<String,String> PROFILE_KEYS=new LinkedHashMap<>();
    static{PROFILE_KEYS.put("fullName","name");PROFILE_KEYS.put("email","email");PROFILE_KEYS.put("phone","phone");
        PROFILE_KEYS.put("birthday","birthday");PROFILE_KEYS.put("country","country");PROFILE_KEYS.put("photo","photo");}

    private final AccountActions account=new AccountActions(){
        @Override public boolean isEmailVerified(){FirebaseUser user=auth.getCurrentUser();return user!=null&&user.isEmailVerified();}
        @Override public void signUp(String fullName,String email,String password){
            if(!beginAccountTask())return;
            auth.signUp(fullName,email,password,accountTask(user->{
                users.create(user.getUid(),fullName,email); // queued by Firestore if offline
                Map<String,Object> cached=new HashMap<>();cached.put("fullName",fullName.trim());cached.put("email",email.trim());
                cacheProfile(cached);
                note("Account created! Check your inbox to verify your email.");
                screenHistory.clear();render("Add Your Pet",false);
            },MainActivity.this::note));
        }
        @Override public void logIn(String email,String password){
            if(!beginAccountTask())return;
            auth.logIn(email,password,accountTask(user->users.load(user.getUid()).addOnCompleteListener(task->{
                Map<String,Object> data=new HashMap<>();data.put("fullName",user.getDisplayName());data.put("email",user.getEmail());
                if(task.isSuccessful()){
                    // Only after a real read: a failed one (offline) must not look like a missing profile.
                    users.fillMissing(user.getUid(),task.getResult(),user.getDisplayName(),user.getEmail());
                    data.putAll(task.getResult());}
                cacheProfile(data);
                screenHistory.clear();render("Home",false);
                scheduleBackup(1000);   // 10.1: logs saved while signed out go to this account now
                CareBackup.get().restore();   // 10.1: pull down care logs this account already has from other devices
            }),MainActivity.this::note));
        }
        @Override public void sendPasswordReset(String email){
            if(!beginAccountTask())return;
            auth.sendPasswordReset(email,accountTask(ignored->{
                note("If an account exists for "+email.trim()+", a reset link is on its way.");render("Log In");
            },MainActivity.this::note));
        }
        @Override public void logOut(){
            auth.logOut();clearLocalAccount();
            screenHistory.clear();render("Welcome",false);
        }
        @Override public void saveProfile(Map<String,String> fields){
            SharedPreferences.Editor editor=preferences.edit();
            for(Map.Entry<String,String> field:fields.entrySet()){
                String key="profile:"+(PROFILE_KEYS.containsKey(field.getKey())?PROFILE_KEYS.get(field.getKey()):field.getKey());
                if(field.getValue().trim().isEmpty())editor.remove(key);else editor.putString(key,field.getValue());
            }
            editor.apply();
            note("Profile saved.");render("Profile");
            syncProfile(new HashMap<>(fields));
        }
        @Override public void changeProfilePhoto(){
            profilePhotoPicker.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());
        }
        @Override public void changePassword(String currentPassword,String newPassword,Consumer<String> done){
            if(!beginAccountTask())return;
            auth.changePassword(currentPassword,newPassword,accountTask(ignored->{done.accept(null);note("Password changed.");},done));
        }
        @Override public void deleteAccount(String currentPassword,Consumer<String> done){
            if(!beginAccountTask())return;
            // users/{uid} is deleted while still signed in, because the rules only let the owner remove it.
            // When pets and logs move to Firestore, delete them inside this lambda too.
            auth.deleteAccount(currentPassword,uid->users.deleteAll(uid),accountTask(ignored->{
                done.accept(null);clearLocalAccount();
                note("Your account has been deleted.");
                screenHistory.clear();render("Welcome",false);
            },done));
        }
        @Override public void setNotification(String key,boolean enabled){
            preferences.edit().putBoolean("notify:"+key,enabled).apply();
            if(enabled)askNotificationPermission();
            FirebaseUser user=auth.getCurrentUser();if(user==null)return;
            users.setNotification(user.getUid(),key,enabled)
                    .addOnFailureListener(error->note("Couldn't sync this setting. It's still saved on this device."));
        }
    };

    private final ActivityResultLauncher<PickVisualMediaRequest> profilePhotoPicker=registerForActivityResult(
            new ActivityResultContracts.PickVisualMedia(),uri->{
                if(uri==null)return;
                users.preparePhoto(getContentResolver(),uri).addOnCompleteListener(task->{
                    if(!task.isSuccessful()){note("That photo couldn't be used. Try another image.");return;}
                    String photo=task.getResult();
                    preferences.edit().putString("profile:photo",photo).apply();
                    render(screen,false);
                    syncProfile(Collections.singletonMap("photo",photo));
                });
            });

    /** Android 13+ blocks notifications until the user allows them; the switch stays saved either way. */
    private final ActivityResultLauncher<String> notificationPermission=registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),granted->{
                if(!granted)note("Notifications are off for PURRFOLIO. You can allow them later in Android Settings.");
            });

    private void askNotificationPermission(){
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.TIRAMISU&&
                ContextCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
    }

    /** Runs one Firebase request at a time so repeated taps don't send duplicates. */
    private boolean beginAccountTask(){if(accountBusy)return false;accountBusy=true;return true;}
    private <T> AuthRepository.Callback<T> accountTask(Consumer<T> success,Consumer<String> failure){
        return new AuthRepository.Callback<T>(){
            @Override public void onSuccess(T value){accountBusy=false;success.accept(value);}
            @Override public void onError(String message){accountBusy=false;failure.accept(message);}
        };
    }

    /**
     * Sends profile changes to Firestore after they are already saved on the device. Offline writes
     * are queued by Firestore and only finish once the device reconnects, so nothing waits on this.
     */
    private void syncProfile(Map<String,?> fields){
        FirebaseUser user=auth.getCurrentUser();if(user==null)return;
        users.update(user.getUid(),new HashMap<>(fields))
                .addOnFailureListener(error->note("Couldn't sync your profile. It's still saved on this device."));
    }

    /** Copies Firestore profile fields and notification switches into the profile:* and notify:* preferences. */
    private void cacheProfile(Map<String,Object> data){
        SharedPreferences.Editor editor=preferences.edit();
        for(Map.Entry<String,String> key:PROFILE_KEYS.entrySet()){Object value=data.get(key.getKey());
            if(value instanceof String&&!((String)value).trim().isEmpty())editor.putString("profile:"+key.getValue(),(String)value);}
        Object notifications=data.get("notifications");
        if(notifications instanceof Map)for(Map.Entry<?,?> entry:((Map<?,?>)notifications).entrySet())
            if(entry.getValue() instanceof Boolean)editor.putBoolean("notify:"+entry.getKey(),(Boolean)entry.getValue());
        editor.apply();
    }

    /** Removes the signed-in user's cached profile and notification switches from this device. */
    private void clearLocalAccount(){
        SharedPreferences.Editor editor=preferences.edit();
        for(String key:PROFILE_KEYS.values())editor.remove("profile:"+key);
        for(String key:UserRepository.NOTIFICATION_DEFAULTS.keySet())editor.remove("notify:"+key);
        editor.apply();
    }

    @Override protected void onCreate(Bundle state){
        requestNotificationPermission();
        BackendHub.get().start(getApplicationContext(), petRefs());
        AppTheme.applySaved(this);super.onCreate(state);
        auth=new AuthRepository();users=new UserRepository();
        preferences=getSharedPreferences("purrfolio_demo",MODE_PRIVATE);
        night=(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        restore();
        startCareBackup();
        initVoiceFollowUpTts();
        if(state!=null){ArrayList<String> history=state.getStringArrayList("screenHistory");if(history!=null)screenHistory.addAll(history);
            petDraft=PetDraft.fromBundle(state.getBundle("petDraft"));}
        String destination=state==null?null:state.getString("screen");
        if(destination==null)destination=(getApplicationInfo().flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0?
                getIntent().getStringExtra("preview_screen"):null;
        if((getApplicationInfo().flags&ApplicationInfo.FLAG_DEBUGGABLE)!=0)previewRole=getIntent().getStringExtra("preview_role");
        // Skip Welcome when Firebase still has a signed-in user from last time.
        String start=auth.getCurrentUser()!=null?"Home":"Welcome";
        render(destination==null?start:destination,false);
    }
    // ---- 10.1 Offline Care Mode: care logs are saved here first and copied to the cloud when online ----
    private final Handler backupHandler=new Handler(Looper.getMainLooper());
    private final Runnable backupNow=()->{CareBackup.get().run();CareBackup.get().syncPendingOps();};
    private ConnectivityManager.NetworkCallback backupNetwork;
    private final CareBackup.Host backupHost=new CareBackup.Host(){
        @Override public List<JSONObject> logs(){return logs;}
        @Override public String petName(String id){for(JSONObject pet:pets)if(petId(pet).equals(id))return pet.optString("name");return "";}
        @Override public void persist(){save();}
    };
    private void startCareBackup(){
        CareBackup.get().attach(this,preferences,backupHost);
        ConnectivityManager manager=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        if(manager!=null){
            // Back up shortly after the connection returns; the wait lets the network finish connecting.
            backupNetwork=new ConnectivityManager.NetworkCallback(){
                @Override public void onAvailable(Network network){scheduleBackup(3000);}};
            try{manager.registerDefaultNetworkCallback(backupNetwork);}catch(RuntimeException error){backupNetwork=null;}
        }
        scheduleBackup(1000);
    }
    private void scheduleBackup(long delayMs){backupHandler.removeCallbacks(backupNow);backupHandler.postDelayed(backupNow,delayMs);}
    private void stopCareBackup(){
        backupHandler.removeCallbacks(backupNow);
        ConnectivityManager manager=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        if(manager!=null&&backupNetwork!=null)try{manager.unregisterNetworkCallback(backupNetwork);}catch(RuntimeException ignored){}
        backupNetwork=null;CareBackup.get().detach(backupHost);
    }
    @Override protected void onResume(){super.onResume();
        // Picks up email verification done in the browser; the result shows the next time Profile is drawn.
        FirebaseUser user=auth.getCurrentUser();if(user!=null)user.reload();
    }
    @Override protected void onSaveInstanceState(Bundle out){
        out.putString("screen",screen);out.putStringArrayList("screenHistory",new ArrayList<>(screenHistory));
        if(petDraft!=null)out.putBundle("petDraft",petDraft.toBundle());
        super.onSaveInstanceState(out);
    }
    private JSONObject selectedPet(){return pets.get(Math.min(Math.max(petIndex,0),pets.size()-1));}
    private String petId(JSONObject pet){if(!pet.has("id")){put(pet,"id",UUID.randomUUID().toString());save();}return pet.optString("id");}
    private String entryPetId(JSONObject entry){String id=entry.optString("petId");if(!id.isEmpty())return id;
        for(JSONObject pet:pets)if(pet.optString("name").equals(entry.optString("pet")))return petId(pet);return "";}
    private SafeJson newLog(JSONObject pet,String kind,String detail){return newLog(pet,kind,detail,"text",System.currentTimeMillis());}
    private SafeJson newLog(JSONObject pet,String kind,String detail,String source){return newLog(pet,kind,detail,source,System.currentTimeMillis());}
    /** Every new care log is built here and saved right after, so 11.2 records it here once for all four ways of logging. */
    private SafeJson newLog(JSONObject pet,String kind,String detail,String source,long occurredAt){
        CareWrites.activityIfShared(petId(pet),"Logged "+kind,shortDetail(detail));
        return new SafeJson()
            .put("id",UUID.randomUUID().toString()).put("petId",petId(pet)).put("pet",pet.optString("name"))
            .put("kind",kind).put("text",detail).put("source",source).put("occurredAt",Long.valueOf(occurredAt))
            .put("date",new SimpleDateFormat("MMM d, yyyy · h:mm a",Locale.getDefault()).format(new Date(occurredAt)));}
    /** Activity log detail: the first 80 characters of a care note. */
    private static String shortDetail(String text){String t=text==null?"":text.trim().replaceAll("\\s+"," ");
        return t.length()>80?t.substring(0,79)+"…":t;}
    private String petName(){return selectedPet().optString("name","Mochi");}
    private void note(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    private void editPetPhoto(){
        JSONObject pet=selectedPet();String photo=pet.optString("photoUri");
        boolean hasPhoto=!photo.isEmpty();
        String[] options=hasPhoto?new String[]{"Choose from device","Remove photo","Cancel"}:
                new String[]{"Choose from device","Cancel"};
        new AlertDialog.Builder(this).setTitle(petName()+"'s photo").setItems(options,(dialog,index)->{
            if(index==0)launchPhotoPicker();
            else if(index==1&&hasPhoto){
                PetPhotoStore.deleteIfOurs(this,photo);   // only deletes files inside filesDir/pets
                pet.remove("photoUri");save();render(screen,false);}
        }).show();
    }
    private void navigateBack(){if(formBackHandler!=null){formBackHandler.run();return;}
        if(!screenHistory.isEmpty()){render(screenHistory.removeLast(),false);return;}
        String target;
        switch(screen){
            case "Create Account":case "Log In":case "Reset Password":target="Welcome";break;
            case "Pet Detail":case "Edit Pet Profile":case "Add Your Pet":case "Pet Profile":target="Pets";break;
            case "Quick Log":case "Voice Log":case "Sound Journal":case "Care History":target="Care";break;
            case "Paperless Inbox":case "Add Document":case "Pet Timeline":case "Pet Passport":case "Browse Records":case "Vaccination Card":target="Records";break;
            case "Personal Information":case "Account Settings":case "Notifications":target="Profile";break;
            case "App Theme":target="Account Settings";break;
            default:target="More";
        }render(target,false);
    }
    private void render(String destination){render(destination,true);}
    private void render(String destination,boolean recordHistory){
        if(destination.startsWith("Quick Log:")){String[] parts=destination.substring("Quick Log:".length()).split(":",2);
            pendingCareCategory=parts[0];pendingCareContext=parts.length>1?parts[1]:"";
            render("Quick Log",recordHistory);return;}
        formBackHandler=null;
        if(PET_FORM_SCREENS.contains(screen)&&!PET_FORM_SCREENS.contains(destination))discardPetDraft();
        if(screen.equals("Add Document")&&!destination.equals("Add Document"))discardPendingCapture();
        if(recordHistory&&!destination.equals(screen))screenHistory.addLast(screen);screen=destination;
        switch(destination){case "Welcome":showWelcome();return;case "App Theme":showAppTheme();return;
            case "Quick Log":showQuickLog();return;case "Care History":showCareHistory();return;
            case "Add Your Pet":showAddPet();return;case "Edit Pet Profile":showEditPet();return;
            case "Pets":showMyPets();return;case "Pet Profile":showPetProfile();return;
            case "Reminders":showReminders();return;case "Calendar":showCareCalendar();return;
            case "Paperless Inbox":showDocuments();return;
            case "Add Document":showAddDocument();return;
            case "Pet Passport":showPassport();return;
            case "Pet Timeline":showTimeline();return;
            // CareCircleScreen shows 3.1's invites saved on this phone, reconciled against 11.1's real
            // Firestore circle when signed in (so a local invite becomes Accepted once it has real access).
            case "Care Circle":showCareCircle();return;
            case "Shared Pet":showSharedPetHub();return;
            case "Shared Reminders":showSharedReminders();return;
            case "Shared Documents":showSharedDocuments();return;
            case "Shared Timeline":showSharedTimeline();return;
            case "Shared Care Circle":if(sharedPet!=null){showCareCircleFor(sharedPet.id,sharedPet.name);return;}break;
            case "Shared Care Circle Access":showSharedCareCircleAccess();return;
            case "Shared Activity Log":showSharedActivityLog();return;}
        if(ReferenceScreens.destinations.contains(destination)){
            View view=new ReferenceScreens(this,selectedPet(),logs,target->{render(target);},
                    ()->{choosePet();},()->{editPetPhoto();},
                    ()->{navigateBack();}).build(destination);
            setContentView(view);ViewCompat.requestApplyInsets(view);return;
        }
        if(PhaseTwoScreens.destinations.contains(destination)){
            View view=new PhaseTwoScreens(this,selectedPet(),pets,logs,reminders,
                    target->{render(target);},()->{choosePet();},
                    index->{petIndex=index;render("Pet Detail");},
                    (values,adding)->{JSONObject updated=adding?new SafeJson():new SafeJson(selectedPet().toString());
                        for(String key:new String[]{"name","species","breed","birthday","sex","notes","photoUri",
                                "medicalInfo","vetClinic","vetPhone",
                                "emergencyContactName","emergencyContactRelation","emergencyContactPhone"})
                            if(values.containsKey(key))put(updated,key,values.get(key));
                        if(adding){pets.add(updated);petIndex=pets.size()-1;}else{put(updated,"id",petId(selectedPet()));pets.set(petIndex,updated);}
                        save();note("Pet profile saved on this device.");render("Pet Detail");},
                    (kind,detail)->{logs.add(0,newLog(selectedPet(),kind,detail));save();note("Care log saved on this device.");render("Care History");},
                    ()->{recognizeVoice();},transcript->{captureVoice(transcript);},
                    ()->{toggleSoundRecording();},this::soundRows,
                    entry->{playRecording(entry);},()->{addReminder();},
                    reminder->{put(reminder,"done",!reminder.optBoolean("done"));save();render("Reminders");},
                    account,()->{navigateBack();},
                    null,adding->{}).build(destination);
            setContentView(view);ViewCompat.requestApplyInsets(view);return;
        }
        render("More");
    }
    private void applyLegacyInsets(View root){
        WindowCompat.setDecorFitsSystemWindows(getWindow(),false);
        getWindow().setStatusBarColor(getColor(R.color.background));getWindow().setNavigationBarColor(getColor(R.color.background));
        WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView()).setAppearanceLightStatusBars(!night);
        WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView()).setAppearanceLightNavigationBars(!night);
        ViewCompat.setOnApplyWindowInsetsListener(root,(view,insets)->{
            androidx.core.graphics.Insets safe=insets.getInsets(WindowInsetsCompat.Type.systemBars()|
                    WindowInsetsCompat.Type.displayCutout()|WindowInsetsCompat.Type.ime());
            view.setPadding(safe.left,safe.top,safe.right,safe.bottom);return insets;});
        ViewCompat.requestApplyInsets(root);
    }
    private void bindLegacyHeader(LegacyScreenHeaderBinding binding,String title){
        binding.screenTitle.setText(title);binding.petChooser.setText(petName()+" ⌄");
        BrandType.apply(binding.backButton,true,600);BrandType.apply(binding.screenTitle,true,600);
        BrandType.apply(binding.petChooser,false,700);
        binding.backButton.setOnClickListener(v->navigateBack());binding.petChooser.setOnClickListener(v->choosePet());
    }
    private void bindCareDock(FloatingBottomNavBinding binding,String screen){
        new ReferenceScreens(this,selectedPet(),target->{render(target);},
                ()->{choosePet();},()->{editPetPhoto();},
                ()->{navigateBack();}).bindDock(binding,screen);
    }

    // ---- Pet screens: Add (2.1), Profile (2.2), Edit (2.3), My Pets (2.4) ----
    private final PetScreenHost petHost=new PetScreenHost(){
        @Override public void go(String destination){render(destination);}
        @Override public void back(){navigateBack();}
        @Override public void choosePhoto(){launchPhotoPicker();}
        @Override public void savePet(Pet pet,boolean adding){commitPet(pet,adding);}
        @Override public void selectPet(int index){sharedPet=null;petIndex=index;render("Pet Detail");}
        @Override public void openSharedPet(SharedPet pet){
            sharedPet=pet;
            if(auth.getCurrentUser()!=null)CareCircleRepository.get().watch(pet.id);
            render("Shared Pet");
        }
        @Override public void addDemoPet(Pet pet){
            pets.add(pet.withId(UUID.randomUUID().toString()).toJson());
            petIndex=pets.size()-1;
            save();note("Added to your pets on this device.");
            render("Pets",false);
        }
        @Override public void exitForm(){
            formBackHandler=null;   // otherwise navigateBack() calls the handler again and re-asks
            discardPetDraft();
            navigateBack();
        }
        @Override public void setBackHandler(Runnable handler){formBackHandler=handler;}
        @Override public void dial(String phone){
            try{startActivity(new Intent(Intent.ACTION_DIAL,Uri.parse("tel:"+phone.replaceAll("[^0-9+]",""))));}
            catch(android.content.ActivityNotFoundException error){
                new AlertDialog.Builder(MainActivity.this).setTitle("Frontend preview")
                        .setMessage("No dialer app is available on this device.").setPositiveButton("OK",null).show();}
        }
        @Override public void shareText(String title,String body){
            Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT,title).putExtra(Intent.EXTRA_TEXT,body);
            try{startActivity(Intent.createChooser(send,title));}
            catch(android.content.ActivityNotFoundException error){
                new AlertDialog.Builder(MainActivity.this).setTitle("Frontend preview")
                        .setMessage("No app is available to share with on this device.").setPositiveButton("OK",null).show();}
        }
        @Override public View dock(String dockScreen){
            return new ReferenceScreens(MainActivity.this,selectedPet(),target->{render(target);},
                    ()->{choosePet();}).dock(dockScreen);
        }
    };
    private List<Pet> savedPets(){List<Pet> result=new ArrayList<>();for(JSONObject pet:pets)result.add(Pet.fromJson(pet));return result;}
    private void showContent(View view){setContentView(view);ViewCompat.requestApplyInsets(view);}
    private void showAddPet(){
        if(petDraft==null||petDraft.mode!=PetDraft.ADD)petDraft=PetDraft.forNewPet();
        showContent(new AddPetFlow(this,petDraft,savedPets(),petHost).build());
    }
    private void showEditPet(){
        Pet current=Pet.fromJson(selectedPet());
        if(petDraft==null||petDraft.mode!=PetDraft.EDIT||!petDraft.id.equals(current.id))petDraft=PetDraft.forEdit(current);
        showContent(new EditPetScreen(this,petDraft,savedPets(),petHost).build());
    }
    private void showMyPets(){
        sharedPet=null;
        if(auth.getCurrentUser()!=null)CareCircleRepository.loadSharedWithMe(list->{
            boolean changed=!sameSharedPets(sharedPets,list);
            sharedPets=list;
            if(changed&&screen.equals("Pets"))render("Pets",false);
        });
        showContent(new MyPetsScreen(this,savedPets(),petId(selectedPet()),sharedPets,petHost).build());
    }
    private static boolean sameSharedPets(List<SharedPet> current,List<SharedPet> updated){
        if(current.size()!=updated.size())return false;
        for(int i=0;i<current.size();i++){
            SharedPet a=current.get(i),b=updated.get(i);
            if(!a.id.equals(b.id)||!a.name.equals(b.name)||
                    !a.ownerId.equals(b.ownerId)||!a.ownerName.equals(b.ownerName))return false;
        }
        return true;
    }
    private void showPetProfile(){showContent(new PetProfileScreen(this,Pet.fromJson(selectedPet()),petHost).build());}
    /** 3.1 Care Circle for the selected local pet: the people invited, saved on this phone. */
    private void showCareCircle(){showCareCircleFor(petId(selectedPet()),selectedPet().optString("name"));}
    /**
     * 3.1 Care Circle for any pet (local or shared with me): local invites (CaregiverRepository), reconciled
     * against the real 11.1 Firestore circle when signed in, so a local invite becomes Accepted once its
     * email is actually a member, and the owner can "Grant access" to turn a pending one into real access.
     */
    private void showCareCircleFor(String id,String name){
        CaregiverRepository repo=CaregiverRepository.inPreferences(preferences);
        // Owner unless a role was saved for this pet. A debug preview role wins, without being saved.
        String viewerRole=previewRole!=null?CaregiverRules.viewerRoleOrDefault(previewRole)
                :ViewerRoleRepository.inPreferences(preferences).forPet(id);
        CareCircleRepository circleRepo=CareCircleRepository.get();
        if(auth.getCurrentUser()!=null){
            circleRepo.watch(id);
            circleRepo.reconcileInvites(id,repo,changed->{if(changed&&("Care Circle".equals(screen)||"Shared Pet".equals(screen)))render(screen,false);});
        }
        boolean forSharedPet=sharedPet!=null&&id.equals(sharedPet.id);
        showContent(new CareCircleScreen(this,id,name,viewerRole,CareCircleRepository.uid(),()->repo.forPet(id),
                ()->auth.getCurrentUser()==null?null:circleRepo.circle(),
                forSharedPet?"Shared Care Circle Access":"Care Circle Access",
                forSharedPet?"Shared Activity Log":"Activity Log",petHost,
                new CareCircleScreen.Callbacks(){
                    @Override public String invite(String contact,String role){
                        // The screen already checked; this is the one that saves, so it checks too.
                        if(!CaregiverRules.canManage(viewerRole))return "Only the owner can invite people.";
                        String problem=CaregiverRules.inviteError(repo.forPet(id),id,contact);
                        if(problem!=null)return problem;
                        repo.add(new Caregiver(UUID.randomUUID().toString(),id,contact,role,
                                CaregiverRules.STATUS_PENDING,System.currentTimeMillis()));
                        return null;}
                    @Override public void cancelInvite(Caregiver person){if(CaregiverRules.canManage(viewerRole))repo.remove(person.id);}
                    @Override public void grantAccess(Caregiver person,Consumer<String> done){
                        circleRepo.addCaregiver(person.contact,person.role,done::accept);}
                }).build());}
    private void showTimeline(){
        String id=petId(selectedPet());BackendHub.get().watchDocuments(id);
        showContent(new TimelineScreen(this,selectedPet().optString("name"),()->timelineEntries(id),auth.getCurrentUser()!=null,petHost,this::openTimelineDocument).build());}

    // ---- 3.1 Care Circle / pet sync: a pet someone else shared with the signed-in user ----
    private PetRef sharedRef(){return new PetRef(sharedPet.id,sharedPet.name);}
    /** A synthetic pet JSON with just id+name, the only fields PhaseTwoScreens' Care Circle and Activity
        Log destinations read, so those screens work for a shared pet without it being a local pet. */
    private JSONObject sharedPetJson(){return new SafeJson().put("id",sharedPet.id).put("name",sharedPet.name);}
    private void showSharedPetHub(){
        if(sharedPet==null){render("Pets",false);return;}
        CareCircleRepository repo=auth.getCurrentUser()==null?null:CareCircleRepository.get();
        CareCircleRepository.Status status=auth.getCurrentUser()==null?CareCircleRepository.Status.SIGNED_OUT:repo.status();
        CareAccess.Circle circle=repo==null?null:repo.circle();
        showContent(new SharedPetScreen(this,sharedPet,status,circle,CareCircleRepository.uid(),new SharedPetScreen.Host(){
            @Override public void go(String destination){render(destination);}
            @Override public void back(){navigateBack();}
        }).build());
    }
    private void showSharedReminders(){
        if(sharedPet==null){render("Pets",false);return;}
        ScreenRemindersBinding binding=ScreenRemindersBinding.inflate(getLayoutInflater());setContentView(binding.getRoot());
        applyLegacyInsets(binding.remindersRoot);bindSharedHeader(binding.header,"Reminders");bindCareDock(binding.bottomNav,"Reminders");
        new RemindersScreen(this,binding,Collections.singletonList(sharedRef()),sharedRef()).bind();
    }
    private void showSharedDocuments(){
        if(sharedPet==null){render("Pets",false);return;}
        ScreenDocumentsBinding binding=ScreenDocumentsBinding.inflate(getLayoutInflater());setContentView(binding.getRoot());
        applyLegacyInsets(binding.documentsRoot);bindSharedHeader(binding.header,"Documents");bindCareDock(binding.bottomNav,"Browse Records");
        new DocumentsScreen(this,binding,sharedRef(),
                ()->note("Adding documents for a pet shared with you isn't available yet.")).bind();
    }
    private void showSharedTimeline(){
        if(sharedPet==null){render("Pets",false);return;}
        BackendHub.get().watchDocuments(sharedPet.id);
        showContent(new TimelineScreen(this,sharedPet.name,()->timelineEntries(sharedPet.id),
                auth.getCurrentUser()!=null,petHost,this::openTimelineDocument).build());
    }
    /** Same legacy header as bindLegacyHeader, but naming the shared pet instead of selectedPet(). */
    private void bindSharedHeader(LegacyScreenHeaderBinding binding,String title){
        binding.screenTitle.setText(title);binding.petChooser.setText(sharedPet.name+" ⌄");
        BrandType.apply(binding.backButton,true,600);BrandType.apply(binding.screenTitle,true,600);
        BrandType.apply(binding.petChooser,false,700);
        binding.backButton.setOnClickListener(v->navigateBack());binding.petChooser.setOnClickListener(v->render("Shared Pet"));
    }
    /** PhaseTwoScreens' "Care Circle Access" and "Activity Log", built for a shared pet instead of selectedPet().
        Its own internal navigation between those two and "Care Circle" is kept inside the shared-pet flow. */
    private View sharedPhaseTwo(String destination){
        Consumer<String> sharedGo=dest->{switch(dest){
            case "Care Circle":render("Shared Care Circle");return;
            case "Care Circle Access":render("Shared Care Circle Access");return;
            case "Activity Log":render("Shared Activity Log");return;
            default:render(dest);}};
        return new PhaseTwoScreens(this,sharedPetJson(),pets,logs,reminders,sharedGo,()->{},
                index->{},(values,adding)->{},(kind,detail)->{},()->{},t->{},()->{},
                Collections::emptyList,e->{},()->{},r->{},account,this::navigateBack,null,adding->{}).build(destination);
    }
    private void showSharedCareCircleAccess(){
        if(sharedPet==null){render("Pets",false);return;}
        showContent(sharedPhaseTwo("Care Circle Access"));
    }
    private void showSharedActivityLog(){
        if(sharedPet==null){render("Pets",false);return;}
        showContent(sharedPhaseTwo("Activity Log"));
    }
    /** A document row was tapped in the timeline. It is either saved on this phone or an online one. */
    private void openTimelineDocument(String documentId){
        for(LocalDocument local:LocalDocumentRepository.inPreferences(preferences).list()){
            if(local.id.equals(documentId)){DocumentFileStore.open(this,local);return;}
        }
        for(PetDocument online:BackendHub.get().documents()){
            if(online.id.equals(documentId)){DocumentRepository.open(this,online);return;}
        }
        Toast.makeText(this,"This document is no longer available.",Toast.LENGTH_SHORT).show();
    }
    /** Raw rows for one pet: its care logs (local), plus reminders and documents from BackendHub. */
    private List<TimelineEntry> timelineEntries(String petId){
        List<TimelineEntry> out=new ArrayList<>();
        for(JSONObject e:logs)if(petId.equals(entryPetId(e)))
            out.add(TimelineEntry.log(e.optString("id"),e.optString("kind"),e.optString("text"),e.optLong("occurredAt",0)));
        BackendHub hub=BackendHub.get();
        for(Reminder r:hub.reminders())if(petId.equals(r.petId))
            out.add(TimelineEntry.reminder(r.id,r.category,r.title,r.detail,r.timeMillis,r.lastDoneAt,r.repeatDaily));
        for(PetDocument d:hub.documents())
            out.add(TimelineEntry.document(d.id,d.type,d.title,d.addedAt));
        // Documents saved on this phone (5.1) need no sign-in, so they show here either way.
        for(LocalDocument d:LocalDocumentRepository.inPreferences(preferences).forPet(petId))
            out.add(TimelineEntry.document(d.id,d.type,d.title,d.addedAt));
        return out;}
    private void showPassport(){showContent(new PassportScreen(this,Pet.fromJson(selectedPet()),petHost).build());}
    private void commitPet(Pet pet,boolean adding){
        PetDraft draft=petDraft;
        if(adding){pets.add(pet.toJson());petIndex=pets.size()-1;}
        else{
            int index=-1;for(int i=0;i<pets.size();i++)if(pets.get(i).optString("id").equals(pet.id)){index=i;break;}
            if(index<0)return;
            pet.writeInto(pets.get(index));petIndex=index;   // keeps keys other people added
            if(draft!=null&&!draft.originalPhotoUri.trim().isEmpty()&&!draft.originalPhotoUri.equals(pet.photoUri))
                PetPhotoStore.deleteIfOurs(this,draft.originalPhotoUri);
            CareWrites.activityIfShared(pet.id,"Edited pet profile",pet.name);
        }
        petDraft=null;   // null BEFORE render, or discardPetDraft() deletes the photo we just saved
        formBackHandler=null;
        save();note("Pet profile saved on this device.");
        if(adding)render("Pet Detail",false);else navigateBack();
    }
    private void discardPetDraft(){
        if(petDraft!=null&&!petDraft.photoUri.equals(petDraft.originalPhotoUri))
            PetPhotoStore.deleteIfOurs(this,petDraft.photoUri);
        petDraft=null;
    }
    private void launchPhotoPicker(){
        petPhotoPicker.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());
    }
    private void onPetPhotoPicked(Uri uri){
        PetDraft draft=petDraft;
        if(draft!=null&&PET_FORM_SCREENS.contains(screen)){
            String saved=PetPhotoStore.importPhoto(this,uri,draft.id);
            if(saved==null){note("Couldn't use that photo.");return;}
            if(!draft.photoUri.equals(draft.originalPhotoUri))PetPhotoStore.deleteIfOurs(this,draft.photoUri);
            draft.photoUri=saved;
        }else{
            JSONObject pet=selectedPet();
            String saved=PetPhotoStore.importPhoto(this,uri,petId(pet));
            if(saved==null){note("Couldn't use that photo.");return;}
            PetPhotoStore.deleteIfOurs(this,pet.optString("photoUri"));
            put(pet,"photoUri",saved);save();
        }
        render(screen,false);
    }
    private void showQuickLog(){
        ScreenQuickLogBinding binding=ScreenQuickLogBinding.inflate(getLayoutInflater());setContentView(binding.getRoot());
        applyLegacyInsets(binding.quickLogRoot);bindLegacyHeader(binding.header,"Quick Log");bindCareDock(binding.bottomNav,"Quick Log");
        BrandType.apply(binding.eyebrow,false,700);BrandType.apply(binding.pageTitle,true,600);
        BrandType.apply(binding.pageSubtitle,false,400);BrandType.apply(binding.activityLabel,false,700);
        BrandType.apply(binding.saveButton,false,700);binding.pageSubtitle.setText("A quick record for "+petName()+".");
        List<String> categories=Arrays.asList("Feeding","Medication","Vitamins","Water","Playtime","Grooming","Vet Visit","Other");
        binding.categorySpinner.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,categories));
        binding.categorySpinner.setSelection(Math.max(0,categories.indexOf(pendingCareCategory)));
        binding.detailInput.setHint(pendingCareContext.isEmpty()?"What care did you provide?":
                "What did "+petName()+" have or do for "+pendingCareContext.toLowerCase(Locale.getDefault())+"?");
        pendingCareCategory="Feeding";pendingCareContext="";
        binding.saveButton.setOnClickListener(v->{String detail=binding.detailInput.getText().toString().trim();
            if(detail.isEmpty())note("Add a short care note first.");
            else{logs.add(0,newLog(selectedPet(),categories.get(binding.categorySpinner.getSelectedItemPosition()),detail));
                save();note("Care log saved on this device.");render("Care History");}});
    }
    private void showCareHistory(){
        ScreenCareHistoryBinding binding=ScreenCareHistoryBinding.inflate(getLayoutInflater());setContentView(binding.getRoot());
        applyLegacyInsets(binding.careHistoryRoot);bindLegacyHeader(binding.header,"Care History");bindCareDock(binding.bottomNav,"Care History");
        BrandType.apply(binding.eyebrow,false,700);BrandType.apply(binding.pageTitle,true,600);
        BrandType.apply(binding.pageSubtitle,false,400);BrandType.apply(binding.newEntryButton,false,700);
        binding.pageSubtitle.setText("your saved care moments");
        String id=petId(selectedPet());List<JSONObject> filtered=new ArrayList<>();
        for(JSONObject entry:logs)if(entryPetId(entry).equals(id))filtered.add(entry);
        filtered.sort(Comparator.comparingLong((JSONObject e)->e.optLong("occurredAt",0)).reversed());
        if(filtered.isEmpty()){
            CareHistoryEmptyBinding empty=CareHistoryEmptyBinding.inflate(getLayoutInflater(),binding.entryContainer,false);
            BrandType.apply(empty.emptyTitle,false,700);BrandType.apply(empty.emptyDescription,false,400);
            binding.entryContainer.addView(empty.getRoot());
        }
        for(JSONObject entry:filtered){
            CareHistoryEntryBinding item=CareHistoryEntryBinding.inflate(getLayoutInflater(),binding.entryContainer,false);
            item.entryTitle.setText(entry.optString("kind"));
            item.entryDescription.setText(entry.optString("date")+" • "+entry.optString("text"));
            BrandType.apply(item.entryIcon,true,600);BrandType.apply(item.entryTitle,false,700);
            BrandType.apply(item.entryDescription,false,400);
            item.getRoot().setOnClickListener(v->{String[] actions=entry.optString("audioFile").isEmpty()?
                    new String[]{"Edit","Delete"}:new String[]{"Play recording","Edit","Delete"};
                new AlertDialog.Builder(this).setTitle(entry.optString("kind"))
                        .setItems(actions,(d,index)->{switch(actions[index]){case "Play recording":playRecording(entry);break;
                            case "Edit":editLog(entry);break;case "Delete":confirmDelete(entry);break;}})
                        .setNegativeButton("Close",null).show();});
            binding.entryContainer.addView(item.getRoot());
        }
        binding.newEntryButton.setOnClickListener(v->render("Quick Log"));
    }
    private void editLog(JSONObject entry){
        DialogEditCareEntryBinding binding=DialogEditCareEntryBinding.inflate(getLayoutInflater());
        String[] kinds={"Feeding","Medication","Vitamins","Water","Playtime","Grooming","Vet Visit","Other","Observation"};
        binding.category.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,kinds));
        binding.category.setSelection(Math.max(0,Arrays.asList(kinds).indexOf(entry.optString("kind"))));
        binding.detail.setText(entry.optString("text"));
        new AlertDialog.Builder(this).setTitle("Edit care entry").setView(binding.getRoot())
                .setPositiveButton("Save",(d,w)->{String value=binding.detail.getText().toString().trim();
                    if(value.isEmpty()){note("Add a short care note first.");return;}
                    put(put(entry,"kind",binding.category.getSelectedItem().toString()),"text",value);
                    CareWrites.activityIfShared(entryPetId(entry),"Edited care log",entry.optString("kind")+" · "+shortDetail(value));
                    // 10.1: the cloud already has this log, so queue the edit instead of waiting for a fresh upload.
                    if(CareSyncRules.isSynced(entry))CareBackup.get().queueUpdate(entry);
                    save();render("Care History");}).setNegativeButton("Cancel",null).show();
    }
    private void confirmDelete(JSONObject entry){
        new AlertDialog.Builder(this).setTitle("Delete care entry?")
                .setMessage("This removes the entry and its audio from this device.")
                .setPositiveButton("Delete",(d,w)->{String audio=entry.optString("audioFile");
                    if(!audio.isEmpty())new File(getFilesDir(),audio).delete();
                    CareWrites.activityIfShared(entryPetId(entry),"Deleted care log",entry.optString("kind"));
                    // 10.1: the cloud only allows deleting a log already marked "deleting", so queue that two-step delete.
                    if(CareSyncRules.isSynced(entry))CareBackup.get().queueDelete(entry);
                    logs.remove(entry);save();render("Care History");}).setNegativeButton("Cancel",null).show();
    }
    private void recognizeVoice(){
        voicePendingField=null;
        launchRecognizer("Describe your pet's care");
    }
    private void launchRecognizer(String prompt){
        Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT,prompt);
        try{speechResult.launch(intent);}
        catch(Exception error){
            String field=voicePendingField;voicePendingField=null;
            if(field!=null)showVoiceConfirmDialog(voiceDraft);
            else note("Speech recognition is unavailable on this device.");
        }
    }
    private List<String> petNames(){List<String> names=new ArrayList<>();for(JSONObject pet:pets)names.add(pet.optString("name"));return names;}
    private void initVoiceFollowUpTts(){
        tts=new TextToSpeech(this,status->ttsReady=status==TextToSpeech.SUCCESS);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
            @Override public void onStart(String utteranceId){}
            @Override public void onDone(String utteranceId){runOnUiThread(MainActivity.this::launchFollowUpRecognition);}
            @Override public void onError(String utteranceId){runOnUiThread(MainActivity.this::launchFollowUpRecognition);}
        });
    }
    /** Entry point after the first recognized transcript: ask aloud for whatever is still missing. */
    private void captureVoice(String transcript){
        voiceDraft=CareCapture.parse(transcript,petNames());
        voiceFollowUps=0;
        continueVoiceFollowUp();
    }
    private void continueVoiceFollowUp(){
        String field=CareCapture.firstMissingField(voiceDraft);
        if(field!=null&&voiceFollowUps<3&&tts!=null&&ttsReady){
            voicePendingField=field;voiceFollowUps++;
            if(tts.speak(CareCapture.questionFor(field),TextToSpeech.QUEUE_FLUSH,null,"voice_followup")==TextToSpeech.SUCCESS)return;
            voicePendingField=null;
        }
        showVoiceConfirmDialog(voiceDraft);
    }
    private void launchFollowUpRecognition(){
        if(voicePendingField==null)return;
        launchRecognizer(CareCapture.questionFor(voicePendingField));
    }
    /** The answer to a follow-up question; a null transcript means recognition failed or was cancelled. */
    private void onVoiceFollowUpAnswer(String heard){
        String field=voicePendingField;voicePendingField=null;
        if(heard==null){showVoiceConfirmDialog(voiceDraft);return;}
        String value=CareCapture.parseField(field,heard,petNames());
        if(value!=null)voiceDraft=voiceDraft.withField(field,value);
        continueVoiceFollowUp();
    }
    private void highlightIfMissing(View field,boolean missing){
        if(missing)field.setBackgroundColor(0x33FF5252);
    }
    private void showVoiceConfirmDialog(CareCapture.Draft draft){
        String transcript=draft.getTranscript();
        List<String> petNames=petNames();
        DialogConfirmVoiceCareBinding binding=DialogConfirmVoiceCareBinding.inflate(getLayoutInflater());
        binding.transcript.setText("Heard: "+transcript);
        List<String> names=new ArrayList<>();names.add("Select pet");names.addAll(petNames);
        binding.pet.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,names));
        binding.pet.setSelection(Math.max(0,names.indexOf(draft.getPet())));
        String[] kinds={"Select activity","Feeding","Medication","Vitamins","Water","Playtime","Grooming","Vet Visit","Other"};
        binding.activity.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,kinds));
        binding.activity.setSelection(Math.max(0,Arrays.asList(kinds).indexOf(draft.getActivity())));
        binding.amount.setText(draft.getAmount()==null?"":draft.getAmount());
        binding.time.setText(draft.getTime()==null?"":draft.getTime());
        highlightIfMissing(binding.pet,draft.getPet()==null);
        highlightIfMissing(binding.activity,draft.getActivity()==null);
        if(draft.getAmount()==null&&CareCapture.needsAmount(draft.getActivity()))binding.amount.setError("Add an amount");
        if(draft.getTime()==null)binding.time.setError("Enter the time");
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Confirm care details").setView(binding.getRoot())
                .setPositiveButton("Save",null).setNegativeButton("Cancel",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(binding.pet.getSelectedItemPosition()==0){note("Choose the pet.");return;}
            if(binding.activity.getSelectedItemPosition()==0){note("Choose the activity.");return;}
            if(binding.time.getText().toString().trim().isEmpty()){binding.time.setError("Enter the time");return;}
            JSONObject pet=pets.get(binding.pet.getSelectedItemPosition()-1);
            List<String> parts=new ArrayList<>();String amount=binding.amount.getText().toString().trim();
            if(!amount.isEmpty())parts.add(amount);parts.add("at "+binding.time.getText().toString().trim());parts.add(transcript);
            logs.add(0,newLog(pet,binding.activity.getSelectedItem().toString(),String.join(" · ",parts),"voice")
                    .put("transcript",transcript).put("amount",amount));save();dialog.dismiss();note("Care log saved on this device.");render("Care History");
        }));dialog.show();
    }
    private List<JSONObject> soundRows(){List<JSONObject> result=new ArrayList<>();String id=petId(selectedPet());
        // "audio" source, not audioFile presence: a log restored from another device (10.1) has no local file.
        for(JSONObject entry:logs)if(entryPetId(entry).equals(id)&&"audio".equals(entry.optString("source")))result.add(entry);return result;}
    private void toggleSoundRecording(){if(recorder!=null){stopSoundRecording();return;}
        if(ContextCompat.checkSelfPermission(this,Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)
            audioPermission.launch(Manifest.permission.RECORD_AUDIO);else startSoundRecording();}
    private void startSoundRecording(){File file=new File(getFilesDir(),"sound_"+UUID.randomUUID()+".m4a");
        try{MediaRecorder active=new MediaRecorder();active.setAudioSource(MediaRecorder.AudioSource.MIC);
            active.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);active.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            active.setOutputFile(file.getAbsolutePath());active.prepare();active.start();recorder=active;
            recordingFile=file;recordingStartedAt=System.currentTimeMillis();
            note("Recording started. Tap the button again to stop.");
        }catch(Exception error){if(recorder!=null)recorder.release();recorder=null;file.delete();note("Could not start audio recording.");}}
    private void stopSoundRecording(){File file=recordingFile;if(file==null)return;
        long duration=System.currentTimeMillis()-recordingStartedAt;boolean success;
        try{if(recorder!=null)recorder.stop();success=true;}catch(Exception error){success=false;}
        if(recorder!=null)recorder.release();recorder=null;recordingFile=null;
        if(!success||duration<1000){file.delete();note("Record at least one second of audio.");return;}
        EditText input=new EditText(this);input.setHint("What did you hear? (e.g. coughing)");
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Save sound observation").setView(input)
                .setPositiveButton("Save",null).setNegativeButton("Discard",(d,w)->file.delete())
                .setOnCancelListener(d->file.delete()).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String detail=input.getText().toString().trim();if(detail.isEmpty()){input.setError("Describe the sound");return;}
            logs.add(0,newLog(selectedPet(),"Observation",detail,"audio",recordingStartedAt)
                    .put("audioFile",file.getName()).put("durationMs",Long.valueOf(duration)));
            save();dialog.dismiss();render("Sound Journal");}));dialog.show();
    }
    private void playRecording(JSONObject entry){String audio=entry.optString("audioFile");
        if(audio.isEmpty()){
            // 10.1: this log was restored from another device; the recording itself never left that phone.
            note("audio".equals(entry.optString("source"))?"Recording is on the original phone.":"Recording file is missing.");
            return;
        }
        File file=new File(getFilesDir(),audio.substring(audio.lastIndexOf('/')+1));
        if(!file.isFile()){note("Recording file is missing.");return;}
        if(player!=null)player.release();
        try{player=new MediaPlayer();player.setDataSource(file.getAbsolutePath());player.prepare();
            player.setOnCompletionListener(done->{done.release();player=null;});player.start();
        }catch(Exception error){note("Could not play this recording.");}}
    @Override protected void onDestroy(){stopCareBackup();if(recorder!=null)recorder.release();
        if(recordingFile!=null)recordingFile.delete();if(player!=null)player.release();
        if(tts!=null){tts.stop();tts.shutdown();}super.onDestroy();}
    private void setSystemBars(int color){WindowCompat.setDecorFitsSystemWindows(getWindow(),false);
        getWindow().setStatusBarColor(getColor(color));getWindow().setNavigationBarColor(getColor(color));
        WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView()).setAppearanceLightStatusBars(!night);
        WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView()).setAppearanceLightNavigationBars(!night);}
    private void showWelcome(){setSystemBars(R.color.welcome_background);
        ScreenWelcomeBinding binding=ScreenWelcomeBinding.inflate(getLayoutInflater());setContentView(binding.getRoot());
        if(night)binding.welcomeLogo.clearColorFilter();
        else binding.welcomeLogo.setColorFilter(getColor(R.color.welcome_primary),PorterDuff.Mode.SRC_IN);
        ViewCompat.setOnApplyWindowInsetsListener(binding.welcomeRoot,(view,insets)->{
            androidx.core.graphics.Insets safe=insets.getInsets(WindowInsetsCompat.Type.systemBars()|
                    WindowInsetsCompat.Type.displayCutout());view.setPadding(safe.left,safe.top,safe.right,safe.bottom);return insets;});
        ViewCompat.requestApplyInsets(binding.welcomeRoot);
        BrandType.apply(binding.getStartedButton,false,700);BrandType.apply(binding.logInButton,false,700);
        binding.getStartedButton.setOnClickListener(v->render("Create Account"));
        binding.logInButton.setOnClickListener(v->render("Log In"));
    }
    private void showAppTheme(){setSystemBars(R.color.welcome_background);
        ScreenAppThemeBinding binding=ScreenAppThemeBinding.inflate(getLayoutInflater());setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.themeRoot,(view,insets)->{
            androidx.core.graphics.Insets safe=insets.getInsets(WindowInsetsCompat.Type.systemBars()|
                    WindowInsetsCompat.Type.displayCutout()|WindowInsetsCompat.Type.ime());
            view.setPadding(safe.left,safe.top,safe.right,safe.bottom);return insets;});
        ViewCompat.requestApplyInsets(binding.themeRoot);
        BrandType.apply(binding.themeHeading,true,600);BrandType.apply(binding.themeSubtitle,false,400);
        binding.themeBack.setOnClickListener(v->navigateBack());
        String selected=AppTheme.selected(this);
        themeOption(binding.lightOption,selected,AppTheme.LIGHT,"Light Mode","Always use PURRFOLIO's light theme.");
        themeOption(binding.darkOption,selected,AppTheme.DARK,"Dark Mode","Always use PURRFOLIO's dark theme.");
        themeOption(binding.systemOption,selected,AppTheme.SYSTEM,"System Default","Follow your device appearance.");
        FloatingBottomNavBinding nav=binding.bottomNav;
        nav.navHome.setOnClickListener(v->render("Home"));nav.navPets.setOnClickListener(v->render("Pets"));
        nav.navLogCare.setOnClickListener(v->render("Care"));nav.navCare.setOnClickListener(v->render("Pet Timeline"));
        nav.navMore.setOnClickListener(v->render("More"));
        for(View cell:new View[]{nav.navHome,nav.navPets,nav.navCare,nav.navMore})
            if(cell instanceof android.view.ViewGroup&&((android.view.ViewGroup)cell).getChildAt(1) instanceof TextView)
                BrandType.apply((TextView)((android.view.ViewGroup)cell).getChildAt(1),false,600);
    }
    private void themeOption(ThemeOptionBinding view,String selected,String choice,String title,String description){
        boolean checked=selected.equals(choice);view.optionTitle.setText(title);view.optionDescription.setText(description);
        BrandType.apply(view.optionTitle,false,700);BrandType.apply(view.optionDescription,false,400);
        view.getRoot().setBackgroundResource(checked?R.drawable.theme_option_selected:R.drawable.theme_option_normal);
        view.optionTitle.setTextColor(getColor(checked?R.color.screen_primary:R.color.screen_text));
        view.optionRadio.setChecked(checked);
        view.getRoot().setContentDescription(title+", "+(checked?"selected":"not selected")+". "+description);
        view.getRoot().setOnClickListener(v->{if(!checked){AppTheme.select(this,choice);render("App Theme");}});
    }
    private void choosePet(){String[] names=new String[pets.size()];for(int i=0;i<pets.size();i++)names[i]=pets.get(i).optString("name");
        new AlertDialog.Builder(this).setTitle("Choose a pet").setItems(names,(d,index)->{sharedPet=null;petIndex=index;render(screen);})
                .setPositiveButton("Add pet",(d,w)->render("Add Your Pet"))
                .setNegativeButton("Cancel",null).show();}
    private void addReminder(){DialogAddReminderBinding binding=DialogAddReminderBinding.inflate(getLayoutInflater());
        new AlertDialog.Builder(this).setTitle("New care reminder").setView(binding.getRoot())
                .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
                    String title=binding.reminderTitle.getText().toString().trim();
                    String when=binding.reminderWhen.getText().toString().trim();
                    if(title.isEmpty()||when.isEmpty()){note("Both fields are required");return;}
                    reminders.add(0,new SafeJson().put("title",title).put("when",when).put("pet",petName()).put("done",Boolean.FALSE));
                    save();render("Reminders");}).show();}
    private void pull(String key,List<JSONObject> output)throws Exception{
        JSONArray array=new JSONArray(preferences.getString(key,"[]"));
        for(int i=0;i<array.length();i++)output.add(array.getJSONObject(i));}
    private void restore(){try{pull("pets",pets);pull("logs",logs);pull("reminders",reminders);}
        catch(Exception error){pets.clear();logs.clear();reminders.clear();}
        for(JSONObject pet:pets)if(!pet.has("id"))put(pet,"id",UUID.randomUUID().toString());
        PetMigrations.moveLegacyWeight(preferences,pets);
        for(JSONObject entry:logs){if(!entry.has("id"))put(entry,"id",UUID.randomUUID().toString());
            if(!entry.has("petId"))for(JSONObject pet:pets)if(pet.optString("name").equals(entry.optString("pet"))){
                put(entry,"petId",pet.optString("id"));break;}}
        if(!pets.isEmpty()||!logs.isEmpty())save();
        if(pets.isEmpty()){
            pets.add(new SafeJson().put("name","Mochi").put("species","Cat").put("breed","Mixed Breed")
                    .put("birthday","2024-09-26").put("sex","Female").put("notes","Playful, loves treats and sunny spots.")
                    .put("medicalInfo","No known allergies. Due for annual vaccination booster in November.")
                    .put("vetClinic","Paws Animal Clinic").put("vetPhone","+63 917 123 4567")
                    .put("emergencyContactName","Gracezel Castrence").put("emergencyContactRelation","Owner")
                    .put("emergencyContactPhone","+63 917 234 5678"));
            pets.add(new SafeJson().put("name","Bailey").put("species","Dog").put("breed","Golden Retriever")
                    .put("birthday","2022-05-13").put("sex","Male").put("notes","Enjoys long walks."));
            for(JSONObject pet:pets)put(pet,"id",UUID.randomUUID().toString());
            save();}}
    private String json(List<JSONObject> items){JSONArray array=new JSONArray();for(JSONObject item:items)array.put(item);return array.toString();}
    private void save(){if(preferences==null)return;preferences.edit().putString("pets",json(pets)).putString("logs",json(logs))
            .putString("reminders",json(reminders)).apply();
        scheduleBackup(1500);}   // 10.1: a new care log is copied up soon after it is saved, when online
    @Override public void onBackPressed(){if(screenHistory.isEmpty()&&(screen.equals("Home")||screen.equals("Welcome")))super.onBackPressed();
        else navigateBack();}
    private List<PetRef> petRefs(){
        List<PetRef> refs=new ArrayList<>();
        for(JSONObject pet:pets)refs.add(new PetRef(petId(pet),pet.optString("name","Pet")));
        return refs;}
    private PetRef currentPet(){
        if(pets.isEmpty())return new PetRef("","Pet");
        return new PetRef(petId(selectedPet()),petName());}
    private void requestNotificationPermission(){
        if(android.os.Build.VERSION.SDK_INT>=33&&androidx.core.content.ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            androidx.core.app.ActivityCompat.requestPermissions(this,new String[]{Manifest.permission.POST_NOTIFICATIONS},4001);}}
    private void showReminders(){
        ScreenRemindersBinding binding=ScreenRemindersBinding.inflate(getLayoutInflater());setContentView(binding.getRoot());
        applyLegacyInsets(binding.remindersRoot);bindLegacyHeader(binding.header,"Reminders");bindCareDock(binding.bottomNav,"Reminders");
        new RemindersScreen(this,binding,petRefs(),currentPet()).bind();}
    private void showCareCalendar(){
        ScreenCareCalendarBinding binding=ScreenCareCalendarBinding.inflate(getLayoutInflater());setContentView(binding.getRoot());
        applyLegacyInsets(binding.calendarRoot);bindLegacyHeader(binding.header,"Calendar");bindCareDock(binding.bottomNav,"Calendar");
        new CareCalendarScreen(this,binding,petRefs()).bind();}
    private void showDocuments(){
        ScreenDocumentsBinding binding=ScreenDocumentsBinding.inflate(getLayoutInflater());setContentView(binding.getRoot());
        applyLegacyInsets(binding.documentsRoot);bindLegacyHeader(binding.header,"Documents");bindCareDock(binding.bottomNav,"Browse Records");
        new DocumentsScreen(this,binding,currentPet(),()->render("Add Document")).bind();}
    /** 5.1 add form. Opened with render("Add Document"); the list stays on "Paperless Inbox". */
    private void showAddDocument(){
        PaperlessInboxScreen.Host host=new PaperlessInboxScreen.Host(){
            @Override public void pickDocument(){documentPicker.launch(new String[]{"application/pdf","image/*"});}
            @Override public void takePhoto(){
                if(ContextCompat.checkSelfPermission(MainActivity.this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)
                    launchCamera();
                else cameraPermission.launch(Manifest.permission.CAMERA);
            }
            @Override public String save(String petId,String title,String type,Uri source,DocumentFileStore.Picked picked){
                String id=UUID.randomUUID().toString();
                String path=DocumentFileStore.save(MainActivity.this,source,petId,id,picked.fileName);
                if(path==null)return "Could not save this file. Check that it is a PDF or image under 10 MB and try again.";
                java.io.File saved=DocumentFileStore.fileFor(MainActivity.this,path);
                LocalDocumentRepository.inPreferences(preferences).add(new LocalDocument(id,petId,title,type,
                        picked.fileName,path,System.currentTimeMillis(),saved==null?0:saved.length()));
                CareWrites.activityIfShared(petId,"Added document",title.trim()+" · "+DocumentRules.typeOrDefault(type));
                note("Document saved on this phone.");
                return null;}
            @Override public void close(){navigateBack();}
        };
        paperless=new PaperlessInboxScreen(this,petRefs(),petId(selectedPet()),host);
        showContent(paperless.build());}
}
