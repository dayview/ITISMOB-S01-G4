package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ReferenceInsightsTest {
    @Test public void insightsCountOnlyRecentLogsForTheSelectedPet() throws JSONException {
        long now=System.currentTimeMillis();
        JSONObject pet=new JSONObject().put("id","mochi").put("name","Mochi");
        JSONObject feeding=new JSONObject().put("petId","mochi").put("kind","Feeding").put("occurredAt",now);
        JSONObject water=new JSONObject().put("petId","mochi").put("kind","Water").put("occurredAt",now);
        JSONObject otherPet=new JSONObject().put("petId","bailey").put("kind","Feeding").put("occurredAt",now);
        JSONObject old=new JSONObject().put("petId","mochi").put("kind","Playtime")
                .put("occurredAt",now-15L*24*60*60*1000);
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            scenario.onActivity(activity->{View screen=new ReferenceScreens(activity,pet,
                    Arrays.asList(feeding,water,otherPet,old),destination->{},()->{},()->{},()->{}).build("Insights");
                activity.setContentView(screen);
                assertNotNull(ViewQuery.findText(screen,"2 care logs this week",true));
                assertNotNull(ViewQuery.findText(screen,"Previous 7 days: 0",false));
                assertNull(ViewQuery.findText(screen,"+20% playtime",false));});
        }
    }

    @Test public void overviewInsightsCardOpensTheRealBreakdown() throws JSONException {
        JSONObject pet=new JSONObject().put("id","mochi").put("name","Mochi");
        AtomicReference<String> destination=new AtomicReference<>();
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            scenario.onActivity(activity->{View screen=new ReferenceScreens(activity,pet,
                    Collections.emptyList(),destination::set,()->{},()->{},()->{}).build("Pet Detail");
                activity.setContentView(screen);
                View title=ViewQuery.findText(screen,"Care insights",true);
                assertNotNull(title);
                ((View)title.getParent().getParent()).performClick();});
        }
        assertEquals("Insights",destination.get());
    }
}
