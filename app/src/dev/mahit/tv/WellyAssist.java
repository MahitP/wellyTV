package dev.mahit.tv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.ResultReceiver;

/**
 * Welly as the TV's assistant: the remote's microphone button (and anything that asks for the assistant) opens the home
 * screen on Welly's tab, listening. On Google TV the voice remote hands its mic button straight to the assistant, never as
 * a key, so this is the only way in; Welly mode makes it the assistant (HomeMode.assistant), Original gives it back.
 * Wellmere can also hand it a question (ACTION_ASK), which Welly answers on its tab, never listening.
 */
public final class WellyAssist extends Activity {
    static final String ACTION_ASK = "dev.mahit.tv.ASK";
    /** The question waiting for the home screen, which runs in this process. Not in its intent: any app can start that. */
    private static String question;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        boolean ask = ACTION_ASK.equals(getIntent().getAction());
        AppLog.w("assistant: Welly (" + getIntent().getAction() + ")");
        boolean theirs = ask && Wellmere.asks(this, getCallingPackage()), nobody = theirs && ProfileManager.locked(this);
        if (ask) question = theirs && !nobody ? Wellmere.question(getIntent().getStringExtra("question")) : null;
        boolean opened = false;
        if (!ask || question != null) {
            try {
                startActivity(new Intent(this, HomeActivity.class).putExtra(ask ? HomeActivity.EXTRA_WELLY_ASKED : HomeActivity.EXTRA_WELLY, true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                opened = true;
            } catch (RuntimeException e) {
                AppLog.w("couldn't open Welly: " + e.getMessage());
            }
        }
        if (ask) {   // FIRST_USER: nobody has picked who's watching. The result itself only reaches Wellmere once it's back in front
            ResultReceiver heard = getIntent().getParcelableExtra("heard");
            if (heard != null) heard.send(opened ? RESULT_OK : nobody ? RESULT_FIRST_USER : RESULT_CANCELED, null);
        }
        finish();
        overridePendingTransition(0, 0);
    }

    /** The question, once. */
    static String take() {
        String q = question;
        question = null;
        return q;
    }
}
