import Foundation
import Speech
import AVFoundation

@objc(SimpleStt) class SimpleStt: CDVPlugin {

    private var audioEngine: AVAudioEngine?
    private var recognitionRequest: SFSpeechAudioBufferRecognitionRequest?
    private var recognitionTask: SFSpeechRecognitionTask?
    private var speechRecognizer: SFSpeechRecognizer?
    private var activeCallbackId: String?
    private var silenceTimer: Timer?
    private var lastTranscript: String = ""

    @objc(start:)
    func start(command: CDVInvokedUrlCommand) {
        let lang = (command.arguments.count > 0 ? command.arguments[0] as? String : nil) ?? ""
        self.activeCallbackId = command.callbackId

        SFSpeechRecognizer.requestAuthorization { authStatus in
            guard authStatus == .authorized else {
                self.sendError("PERMISSION_DENIED")
                return
            }

            AVAudioSession.sharedInstance().requestRecordPermission { granted in
                guard granted else {
                    self.sendError("MIC_PERMISSION_DENIED")
                    return
                }
                DispatchQueue.main.async {
                    self.beginRecording(lang: lang)
                }
            }
        }
    }

    @objc(stop:)
    func stop(command: CDVInvokedUrlCommand) {
        finishRecording(sendResult: true)
        let res = CDVPluginResult(status: CDVCommandStatus_OK)
        self.commandDelegate.send(res, callbackId: command.callbackId)
    }

    private func beginRecording(lang: String) {
        stopAudioEngineOnly()
        lastTranscript = ""

        let locale = lang.isEmpty ? Locale.current : Locale(identifier: lang)
        speechRecognizer = SFSpeechRecognizer(locale: locale) ?? SFSpeechRecognizer()

        guard let recognizer = speechRecognizer, recognizer.isAvailable else {
            sendError("STT_NOT_AVAILABLE")
            return
        }

        do {
            let audioSession = AVAudioSession.sharedInstance()
            try audioSession.setCategory(.record, mode: .measurement, options: .duckOthers)
            try audioSession.setActive(true, options: .notifyOthersOnDeactivation)

            let engine = AVAudioEngine()
            let request = SFSpeechAudioBufferRecognitionRequest()
            request.shouldReportPartialResults = true

            self.audioEngine = engine
            self.recognitionRequest = request

            let inputNode = engine.inputNode
            let recordingFormat = inputNode.outputFormat(forBus: 0)
            inputNode.removeTap(onBus: 0)
            inputNode.installTap(onBus: 0, bufferSize: 1024, format: recordingFormat) { buffer, _ in
                request.append(buffer)
            }

            engine.prepare()
            try engine.start()
            self.resetSilenceTimer(timeout: 5.0)

            self.recognitionTask = recognizer.recognitionTask(with: request) { [weak self] result, error in
                guard let self = self else { return }

                if let result = result {
                    let text = result.bestTranscription.formattedString
                    self.lastTranscript = text

                    if result.isFinal {
                        self.finishRecording(sendResult: true)
                        return
                    } else {
                        self.sendPartial(text)
                        self.resetSilenceTimer()
                    }
                }

                if error != nil {
                    if !self.lastTranscript.isEmpty {
                        self.finishRecording(sendResult: true)
                    } else {
                        self.sendError("RECOGNITION_ERROR")
                    }
                }
            }
        } catch {
            sendError("AUDIO_ENGINE_ERROR")
        }
    }

    private func sendPartial(_ text: String) {
        guard let cbId = activeCallbackId, !text.isEmpty else { return }
        let payload: [String: Any] = [
            "text": text,
            "isFinal": false
        ]
        if let res = CDVPluginResult(status: CDVCommandStatus_OK, messageAs: payload) {
            res.setKeepCallbackAs(true)
            self.commandDelegate.send(res, callbackId: cbId)
        }
    }

    private func resetSilenceTimer(timeout: TimeInterval = 1.5) {
        silenceTimer?.invalidate()
        silenceTimer = Timer.scheduledTimer(withTimeInterval: timeout, repeats: false) { [weak self] _ in
            self?.finishRecording(sendResult: true)
        }
    }

    private func finishRecording(sendResult: Bool) {
        silenceTimer?.invalidate()
        silenceTimer = nil
        stopAudioEngineOnly()

        guard let cbId = activeCallbackId else { return }
        activeCallbackId = nil

        if sendResult && !lastTranscript.isEmpty {
            let payload: [String: Any] = [
                "text": lastTranscript,
                "isFinal": true
            ]
            let res = CDVPluginResult(status: CDVCommandStatus_OK, messageAs: payload)
            self.commandDelegate.send(res, callbackId: cbId)
        } else if sendResult {
            let res = CDVPluginResult(status: CDVCommandStatus_ERROR, messageAs: "NO_MATCH")
            self.commandDelegate.send(res, callbackId: cbId)
        }
    }

    private func stopAudioEngineOnly() {
        audioEngine?.stop()
        audioEngine?.inputNode.removeTap(onBus: 0)
        recognitionRequest?.endAudio()
        recognitionTask?.cancel()
        audioEngine = nil
        recognitionRequest = nil
        recognitionTask = nil
    }

    private func sendError(_ code: String) {
        silenceTimer?.invalidate()
        silenceTimer = nil
        stopAudioEngineOnly()

        guard let cbId = activeCallbackId else { return }
        activeCallbackId = nil

        let res = CDVPluginResult(status: CDVCommandStatus_ERROR, messageAs: code)
        self.commandDelegate.send(res, callbackId: cbId)
    }
}
