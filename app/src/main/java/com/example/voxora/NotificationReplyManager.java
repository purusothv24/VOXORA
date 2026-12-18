package com.example.voxora;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;

import androidx.core.app.RemoteInput;

public class NotificationReplyManager {

    private static final String TAG = "NotifReplyManager";

    private static PendingIntent lastReplyPendingIntent;
    private static RemoteInput lastRemoteInput;

    public static void captureReplyAction(Notification notification) {
        if (notification == null || notification.actions == null) {
            return;
        }

        for (Notification.Action action : notification.actions) {
            if (action == null || action.actionIntent == null) {
                continue;
            }

            android.app.RemoteInput[] remoteInputs = action.getRemoteInputs();
            if (remoteInputs == null || remoteInputs.length == 0) {
                continue;
            }

            for (android.app.RemoteInput input : remoteInputs) {
                if (input != null && input.getResultKey() != null) {
                    lastReplyPendingIntent = action.actionIntent;
                    lastRemoteInput = new RemoteInput.Builder(input.getResultKey()).build();
                    Log.d(TAG, "Reply action captured");
                    return;
                }
            }
        }
    }

    public static boolean hasReplyTarget() {
        return lastReplyPendingIntent != null && lastRemoteInput != null;
    }

    public static boolean sendReply(Context context, String replyText) {
        if (context == null || replyText == null || replyText.trim().isEmpty()) {
            return false;
        }

        if (!hasReplyTarget()) {
            Log.d(TAG, "No reply target available");
            return false;
        }

        try {
            Intent intent = new Intent();
            Bundle results = new Bundle();
            results.putCharSequence(lastRemoteInput.getResultKey(), replyText.trim());
            RemoteInput.addResultsToIntent(
                    new RemoteInput[]{lastRemoteInput},
                    intent,
                    results
            );

            lastReplyPendingIntent.send(context, 0, intent);
            Log.d(TAG, "Reply sent");
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Reply failed", e);
            return false;
        }
    }
}