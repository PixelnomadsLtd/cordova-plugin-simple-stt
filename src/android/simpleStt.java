package com.pixelnomads.stt;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import org.apache.cordova.CallbackContext;
import org.apache.cordova.CordovaPlugin;
import org.apache.cordova.PluginResult;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;

public class SimpleStt extends CordovaPlugin {

    private static final int REQ_RECORD_AUDIO = 9043;
    private SpeechRecognizer speechRecognizer;
    private CallbackContext pendingCallback;
    private String pendingLang = "";

    @Override
    public boolean execute(String action, JSONArray args, CallbackContext callbackContext) throws JSONException {
        if ("start".equals(action)) {
            this.pendingLang = args.optString(0, "");
            this.pendingCallback = callbackContext;

            if (cordova.hasPermission(Manifest.permission.RECORD_AUDIO)) {
                startDirectRecognition();
            } else {
                cordova.requestPermission(this, REQ_RECORD_AUDIO, Manifest.permission.RECORD_AUDIO);
            }
            return true;
        }

        if ("stop".equals(action)) {
            cordova.getActivity().runOnUiThread(() -> {
                if (speechRecognizer != null) {
                    speechRecognizer.stopListening();
                }
            });
            callbackContext.success();
            return true;
        }

        return false;
    }

    @Override
    public void onRequestPermissionResult(int requestCode, String[] permissions, int[] grantResults) throws JSONException {
        if (requestCode != REQ_RECORD_AUDIO) {
            return;
        }
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startDirectRecognition();
        } else if (pendingCallback != null) {
            sendError("MIC_PERMISSION_DENIED");
        }
    }

    private void startDirectRecognition() {
        cordova.getActivity().runOnUiThread(() -> {
            if (!SpeechRecognizer.isRecognitionAvailable(cordova.getActivity())) {
                sendError("STT_NOT_AVAILABLE");
                return;
            }

            destroyRecognizer();

            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(cordova.getActivity());
            speechRecognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) {}
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float rmsdB) {}
                @Override public void onBufferReceived(byte[] buffer) {}
                @Override public void onEndOfSpeech() {}
                @Override public void onEvent(int eventType, Bundle params) {}

                @Override
                public void onPartialResults(Bundle partialResults) {
                    ArrayList<String> matches = partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (matches != null && !matches.isEmpty()) {
                        String text = matches.get(0);
                        if (text != null && !text.isEmpty()) {
                            sendPartial(text);
                        }
                    }
                }

                @Override
                public void onError(int error) {
                    destroyRecognizer();
                    switch (error) {
                        case SpeechRecognizer.ERROR_NO_MATCH:
                        case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                            sendError("NO_MATCH");
                            break;
                        case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                            sendError("MIC_PERMISSION_DENIED");
                            break;
                        default:
                            sendError("RECOGNITION_ERROR_" + error);
                            break;
                    }
                }

                @Override
                public void onResults(Bundle results) {
                    ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    destroyRecognizer();
                    if (matches != null && !matches.isEmpty()) {
                        sendSuccess(matches.get(0));
                    } else {
                        sendError("NO_MATCH");
                    }
                }
            });

            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 5000L);

            if (pendingLang != null && !pendingLang.isEmpty()) {
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, pendingLang);
            }

            speechRecognizer.startListening(intent);
        });
    }

    private void destroyRecognizer() {
        if (speechRecognizer != null) {
            try {
                speechRecognizer.cancel();
                speechRecognizer.destroy();
            } catch (Exception ignored) {}
            speechRecognizer = null;
        }
    }

    private void sendPartial(String text) {
        if (pendingCallback != null) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("text", text);
                obj.put("isFinal", false);
                PluginResult res = new PluginResult(PluginResult.Status.OK, obj);
                res.setKeepCallback(true);
                pendingCallback.sendPluginResult(res);
            } catch (JSONException ignored) {}
        }
    }

    private void sendSuccess(String text) {
        if (pendingCallback != null) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("text", text);
                obj.put("isFinal", true);
                pendingCallback.success(obj);
            } catch (JSONException e) {
                pendingCallback.error("JSON_ERROR");
            }
            pendingCallback = null;
        }
    }

    private void sendError(String code) {
        if (pendingCallback != null) {
            pendingCallback.error(code);
            pendingCallback = null;
        }
    }

    @Override
    public void onDestroy() {
        destroyRecognizer();
        super.onDestroy();
    }
}
