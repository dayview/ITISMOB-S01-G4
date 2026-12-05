package com.purrfolio.mco1;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import android.content.Intent;
import android.view.View;
import android.widget.EditText;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class PasswordVisibilityTest {
    @Test public void loginEyeUpdatesVisibilityAndItsActionLabel() {
        Intent intent=new Intent(ApplicationProvider.getApplicationContext(),MainActivity.class)
                .putExtra("preview_screen","Log In");
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(intent)){
            scenario.onActivity(activity->{View root=activity.getWindow().getDecorView();
                EditText password=(EditText)ViewQuery.findByDescription(root,"Password");
                assertNotNull(password);
                assertNotNull(password.getTransformationMethod());
                View show=ViewQuery.findByDescription(root,"Show password");
                assertNotNull(show);show.performClick();
                assertNull(password.getTransformationMethod());
                View hide=ViewQuery.findByDescription(root,"Hide password");
                assertNotNull(hide);hide.performClick();
                assertNotNull(password.getTransformationMethod());
                assertNotNull(ViewQuery.findByDescription(root,"Show password"));});
        }
    }
}
