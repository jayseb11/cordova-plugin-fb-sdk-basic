package org.apache.cordova.facebook;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;

import com.facebook.AccessToken;
import com.facebook.CallbackManager;
import com.facebook.FacebookCallback;
import com.facebook.FacebookException;
import com.facebook.FacebookOperationCanceledException;
import com.facebook.FacebookSdk;
import com.facebook.FacebookAuthorizationException;
import com.facebook.Profile;
import com.facebook.appevents.AppEventsLogger;
import com.facebook.login.LoginManager;
import com.facebook.login.LoginResult;
import com.facebook.GraphRequest;
import com.facebook.GraphResponse;

import org.apache.cordova.CallbackContext;
import org.apache.cordova.CordovaPlugin;
import org.apache.cordova.PluginResult;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

public class FacebookSDKPlugin extends CordovaPlugin {

    private static final int INVALID_ERROR_CODE = -2;
    private final String TAG = "FacebookSDKPlugin";

    private CallbackManager callbackManager;
    private AppEventsLogger logger;
    private CallbackContext loginContext = null;

    @Override
    protected void pluginInitialize() {
        FacebookSdk.sdkInitialize(cordova.getActivity().getApplicationContext());

        // create callbackManager
        callbackManager = CallbackManager.Factory.create();

        // create AppEventsLogger
        logger = AppEventsLogger.newLogger(cordova.getActivity().getApplicationContext());

        // augment web view to enable hybrid app events
        enableHybridAppEvents();

        LoginManager.getInstance().registerCallback(callbackManager, new FacebookCallback<LoginResult>() {
            @Override
            public void onSuccess(final LoginResult loginResult) {
                GraphRequest.newMeRequest(loginResult.getAccessToken(), new GraphRequest.GraphJSONObjectCallback() {
                    @Override
                    public void onCompleted(JSONObject jsonObject, GraphResponse response) {
                        if (response.getError() != null) {
                            if (loginContext != null) {
                                loginContext.error(getFacebookRequestErrorResponse(response.getError()));
                            }
                            return;
                        }

                        if (loginContext != null) {
                            Log.d(TAG, "returning login object " + jsonObject.toString());
                            loginContext.success(getResponse());
                            loginContext = null;
                        }
                    }
                }).executeAsync();
            }

            @Override
            public void onCancel() {
                FacebookOperationCanceledException e = new FacebookOperationCanceledException();
                if (loginContext != null) {
                    handleError(e, loginContext);
                    loginContext = null;
                }
            }

            @Override
            public void onError(FacebookException e) {
                Log.e("Activity", String.format("Error: %s", e.toString()));
                if (loginContext != null) {
                    handleError(e, loginContext);
                    loginContext = null;
                }

                // Sign-out current instance in case token is still valid for previous user
                if (e instanceof FacebookAuthorizationException) {
                    if (AccessToken.getCurrentAccessToken() != null) {
                        LoginManager.getInstance().logOut();
                    }
                }
            }
        });
    }

    @Override
    public void onResume(boolean multitasking) {
        super.onResume(multitasking);
        AppEventsLogger.activateApp(cordova.getActivity().getApplication());
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent intent) {
        super.onActivityResult(requestCode, resultCode, intent);
        Log.d(TAG, "activity result in plugin: requestCode(" + requestCode + "), resultCode(" + resultCode + ")");
        callbackManager.onActivityResult(requestCode, resultCode, intent);
    }

    @Override
    public boolean execute(String action, JSONArray args, final CallbackContext callbackContext) throws JSONException {
        switch (action) {
            // Configuration
            case "getApplicationId":
                callbackContext.success(FacebookSdk.getApplicationId());
                return true;

            case "setApplicationId":
                executeSetApplicationId(args, callbackContext);
                return true;

            case "setClientToken":
                executeSetClientToken(args, callbackContext);
                return true;

            // Login
            case "login":
                executeLogin(args, callbackContext);
                return true;

            case "loginWithLimitedTracking":
                // Limited login is iOS-only; on Android fall back to standard login
                // but args format differs: [permissions_array, nonce] vs individual permissions
                executeLoginWithLimitedTracking(args, callbackContext);
                return true;

            case "logout":
                if (hasAccessToken()) {
                    LoginManager.getInstance().logOut();
                }
                callbackContext.success();
                return true;

            case "getAccessToken":
                if (hasAccessToken()) {
                    callbackContext.success(AccessToken.getCurrentAccessToken().getToken());
                } else {
                    callbackContext.error("Session not open.");
                }
                return true;

            case "getCurrentProfile":
                executeGetCurrentProfile(args, callbackContext);
                return true;

            case "getLoginStatus":
                executeGetLoginStatus(args, callbackContext);
                return true;

            // Events & Analytics
            case "logEvent":
                executeLogEvent(args, callbackContext);
                return true;

            case "logPurchase":
                executeLogPurchase(args, callbackContext);
                return true;

            case "activateApp":
                cordova.getThreadPool().execute(new Runnable() {
                    @Override
                    public void run() {
                        AppEventsLogger.activateApp(cordova.getActivity().getApplication());
                        callbackContext.success();
                    }
                });
                return true;

            // Tracking & Privacy
            case "setAutoLogAppEventsEnabled":
                executeSetAutoLogAppEventsEnabled(args, callbackContext);
                return true;

            case "setAdvertiserTrackingEnabled":
                // setAdvertiserTrackingEnabled is iOS-only; no-op on Android
                callbackContext.success();
                return true;

            case "setAdvertiserIDCollectionEnabled":
                executeSetAdvertiserIDCollectionEnabled(args, callbackContext);
                return true;

            case "setDataProcessingOptions":
                executeSetDataProcessingOptions(args, callbackContext);
                return true;

            default:
                return false;
        }
    }

    // --- Configuration ---

    private void executeSetApplicationId(JSONArray args, CallbackContext callbackContext) {
        if (args.length() == 0) {
            callbackContext.error("Invalid arguments");
            return;
        }
        try {
            String appId = args.getString(0);
            FacebookSdk.setApplicationId(appId);
            callbackContext.success();
        } catch (JSONException e) {
            callbackContext.error("Error setting application ID");
        }
    }

    private void executeSetClientToken(JSONArray args, CallbackContext callbackContext) {
        if (args.length() == 0) {
            callbackContext.error("Invalid arguments");
            return;
        }
        try {
            String clientToken = args.getString(0);
            FacebookSdk.setClientToken(clientToken);
            callbackContext.success();
        } catch (JSONException e) {
            callbackContext.error("Error setting client token");
        }
    }

    // --- Login ---

    private void executeLogin(JSONArray args, CallbackContext callbackContext) throws JSONException {
        Log.d(TAG, "login FB");

        // Get the permissions
        Set<String> permissions = new HashSet<String>(args.length());
        for (int i = 0; i < args.length(); i++) {
            permissions.add(args.getString(i));
        }

        // Set a pending callback to cordova
        loginContext = callbackContext;
        PluginResult pr = new PluginResult(PluginResult.Status.NO_RESULT);
        pr.setKeepCallback(true);
        loginContext.sendPluginResult(pr);

        // Set up the activity result callback to this class
        cordova.setActivityResultCallback(this);
        LoginManager.getInstance().logIn(cordova.getActivity(), permissions);
    }

    private void executeLoginWithLimitedTracking(JSONArray args, CallbackContext callbackContext) throws JSONException {
        Log.d(TAG, "login FB (limited tracking fallback to standard on Android)");

        // Args format: [permissions_array, nonce] - extract permissions from the first array arg
        Set<String> permissions = new HashSet<String>();
        if (args.length() > 0) {
            JSONArray permArray = args.getJSONArray(0);
            for (int i = 0; i < permArray.length(); i++) {
                permissions.add(permArray.getString(i));
            }
        }

        // Set a pending callback to cordova
        loginContext = callbackContext;
        PluginResult pr = new PluginResult(PluginResult.Status.NO_RESULT);
        pr.setKeepCallback(true);
        loginContext.sendPluginResult(pr);

        // Set up the activity result callback to this class
        cordova.setActivityResultCallback(this);
        LoginManager.getInstance().logIn(cordova.getActivity(), permissions);
    }

    private void executeGetCurrentProfile(JSONArray args, CallbackContext callbackContext) {
        if (Profile.getCurrentProfile() == null) {
            callbackContext.error("No current profile.");
        } else {
            callbackContext.success(getProfile());
        }
    }

    private void executeGetLoginStatus(JSONArray args, CallbackContext callbackContext) {
        boolean force = args.optBoolean(0);
        if (force) {
            AccessToken.refreshCurrentAccessTokenAsync(new AccessToken.AccessTokenRefreshCallback() {
                @Override
                public void OnTokenRefreshed(AccessToken accessToken) {
                    callbackContext.success(getResponse());
                }
                @Override
                public void OnTokenRefreshFailed(FacebookException exception) {
                    callbackContext.success(getResponse());
                }
            });
        } else {
            callbackContext.success(getResponse());
        }
    }

    // --- Events & Analytics ---

    private void executeLogEvent(JSONArray args, CallbackContext callbackContext) throws JSONException {
        if (args.length() == 0) {
            callbackContext.error("Invalid arguments");
            return;
        }

        String eventName = args.getString(0);
        if (args.length() == 1) {
            logger.logEvent(eventName);
            callbackContext.success();
            return;
        }

        // Arguments is greater than 1
        JSONObject params = args.getJSONObject(1);
        Bundle parameters = new Bundle();
        Iterator<String> iter = params.keys();

        while (iter.hasNext()) {
            String key = iter.next();
            try {
                String value = params.getString(key);
                parameters.putString(key, value);
            } catch (JSONException e) {
                Log.w(TAG, "Type in AppEvent parameters was not String for key: " + key);
                try {
                    int value = params.getInt(key);
                    parameters.putInt(key, value);
                } catch (JSONException e2) {
                    Log.e(TAG, "Unsupported type in AppEvent parameters for key: " + key);
                }
            }
        }

        if (args.length() == 2) {
            logger.logEvent(eventName, parameters);
            callbackContext.success();
        }

        if (args.length() == 3) {
            double value = args.getDouble(2);
            logger.logEvent(eventName, value, parameters);
            callbackContext.success();
        }
    }

    private void executeLogPurchase(JSONArray args, CallbackContext callbackContext) throws JSONException {
        if (args.length() < 2 || args.length() > 3) {
            callbackContext.error("Invalid arguments");
            return;
        }
        BigDecimal value = new BigDecimal(args.getString(0));
        String currency = args.getString(1);
        if (args.length() == 3) {
            JSONObject params = args.getJSONObject(2);
            Bundle parameters = new Bundle();
            Iterator<String> iter = params.keys();
            while (iter.hasNext()) {
                String key = iter.next();
                try {
                    String paramValue = params.getString(key);
                    parameters.putString(key, paramValue);
                } catch (JSONException e) {
                    Log.w(TAG, "Type in AppEvent parameters was not String for key: " + key);
                    try {
                        int paramValue = params.getInt(key);
                        parameters.putInt(key, paramValue);
                    } catch (JSONException e2) {
                        Log.e(TAG, "Unsupported type in AppEvent parameters for key: " + key);
                    }
                }
            }
            logger.logPurchase(value, Currency.getInstance(currency), parameters);
        } else {
            logger.logPurchase(value, Currency.getInstance(currency));
        }
        callbackContext.success();
    }

    // --- Tracking & Privacy ---

    private void executeSetAutoLogAppEventsEnabled(JSONArray args, CallbackContext callbackContext) {
        boolean enabled = args.optBoolean(0);
        FacebookSdk.setAutoLogAppEventsEnabled(enabled);
        callbackContext.success();
    }

    private void executeSetAdvertiserIDCollectionEnabled(JSONArray args, CallbackContext callbackContext) {
        boolean enabled = args.optBoolean(0);
        FacebookSdk.setAdvertiserIDCollectionEnabled(enabled);
        callbackContext.success();
    }

    private void executeSetDataProcessingOptions(JSONArray args, CallbackContext callbackContext) throws JSONException {
        if (args.length() == 0) {
            callbackContext.error("Invalid arguments");
            return;
        }

        JSONArray arr = args.getJSONArray(0);
        String[] options = new String[arr.length()];
        for (int i = 0; i < arr.length(); i++) {
            options[i] = arr.getString(i);
        }

        if (args.length() == 1) {
            FacebookSdk.setDataProcessingOptions(options);
        } else {
            int country = args.getInt(1);
            int state = args.getInt(2);
            FacebookSdk.setDataProcessingOptions(options, country, state);
        }
        callbackContext.success();
    }

    // --- Hybrid App Events ---

    private void enableHybridAppEvents() {
        try {
            android.content.Context appContext = cordova.getActivity().getApplicationContext();
            android.content.res.Resources res = appContext.getResources();
            int enableHybridAppEventsId = res.getIdentifier("fb_hybrid_app_events", "bool", appContext.getPackageName());
            boolean enableHybridAppEvents = enableHybridAppEventsId != 0 && res.getBoolean(enableHybridAppEventsId);
            if (enableHybridAppEvents) {
                AppEventsLogger.augmentWebView((android.webkit.WebView) this.webView.getView(), appContext);
                Log.d(TAG, "FB Hybrid app events are enabled");
            } else {
                Log.d(TAG, "FB Hybrid app events are not enabled");
            }
        } catch (Exception e) {
            Log.d(TAG, "FB Hybrid app events cannot be enabled");
        }
    }

    // --- Helper Methods ---

    private boolean hasAccessToken() {
        AccessToken token = AccessToken.getCurrentAccessToken();
        if (token == null)
            return false;
        return !token.isExpired();
    }

    private void handleError(FacebookException exception, CallbackContext context) {
        if (exception.getMessage() != null) {
            Log.e(TAG, exception.toString());
        }
        String errMsg = "Facebook error: " + exception.getMessage();
        int errorCode = INVALID_ERROR_CODE;
        if (exception instanceof FacebookOperationCanceledException) {
            errMsg = "User cancelled dialog";
            errorCode = 4201;
        }

        if (context != null) {
            context.error(getErrorResponse(exception, errMsg, errorCode));
        } else {
            Log.e(TAG, "Error already sent so no context, msg: " + errMsg + ", code: " + errorCode);
        }
    }

    public JSONObject getResponse() {
        String response;
        final AccessToken accessToken = AccessToken.getCurrentAccessToken();
        if (hasAccessToken()) {
            long dataAccessExpirationTimeInterval = accessToken.getDataAccessExpirationTime().getTime() / 1000L;
            Date today = new Date();
            long expiresTimeInterval = (accessToken.getExpires().getTime() - today.getTime()) / 1000L;
            response = "{"
                + "\"status\": \"connected\","
                + "\"authResponse\": {"
                + "\"accessToken\": \"" + accessToken.getToken() + "\","
                + "\"data_access_expiration_time\": \"" + Math.max(dataAccessExpirationTimeInterval, 0) + "\","
                + "\"expiresIn\": \"" + Math.max(expiresTimeInterval, 0) + "\","
                + "\"userID\": \"" + accessToken.getUserId() + "\""
                + "}"
                + "}";
        } else {
            response = "{"
                + "\"status\": \"unknown\""
                + "}";
        }
        try {
            return new JSONObject(response);
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return new JSONObject();
    }

    public JSONObject getFacebookRequestErrorResponse(com.facebook.FacebookRequestError error) {
        String response = "{"
            + "\"errorCode\": \"" + error.getErrorCode() + "\","
            + "\"errorType\": \"" + error.getErrorType() + "\","
            + "\"errorMessage\": \"" + error.getErrorMessage() + "\"";

        if (error.getErrorUserMessage() != null) {
            response += ",\"errorUserMessage\": \"" + error.getErrorUserMessage() + "\"";
        }

        if (error.getErrorUserTitle() != null) {
            response += ",\"errorUserTitle\": \"" + error.getErrorUserTitle() + "\"";
        }

        response += "}";

        try {
            return new JSONObject(response);
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return new JSONObject();
    }

    public JSONObject getErrorResponse(Exception error, String message, int errorCode) {
        if (error instanceof com.facebook.FacebookServiceException) {
            return getFacebookRequestErrorResponse(((com.facebook.FacebookServiceException) error).getRequestError());
        }

        String response = "{";

        if (error instanceof com.facebook.FacebookDialogException) {
            errorCode = ((com.facebook.FacebookDialogException) error).getErrorCode();
        }

        if (errorCode != INVALID_ERROR_CODE) {
            response += "\"errorCode\": \"" + errorCode + "\",";
        }

        if (message == null) {
            message = error.getMessage();
        }

        response += "\"errorMessage\": \"" + message + "\"}";

        try {
            return new JSONObject(response);
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return new JSONObject();
    }

    public JSONObject getProfile() {
        String response;
        final Profile profile = Profile.getCurrentProfile();
        if (profile == null) {
            response = "{}";
        } else {
            response = "{"
                + "\"userID\": \"" + profile.getId() + "\","
                + "\"firstName\": \"" + profile.getFirstName() + "\","
                + "\"lastName\": \"" + profile.getLastName() + "\""
                + "}";
        }
        try {
            return new JSONObject(response);
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return new JSONObject();
    }
}
