var exec = require('cordova/exec');

var SimpleStt = {
    start: function (options, successCallback, errorCallback) {
        var lang = (options && options.language) ? options.language : '';
        var prompt = (options && options.prompt) ? options.prompt : '';
        exec(successCallback, errorCallback, 'SimpleStt', 'start', [lang, prompt]);
    },
    stop: function (successCallback, errorCallback) {
        exec(successCallback, errorCallback, 'SimpleStt', 'stop', []);
    }
};

module.exports = SimpleStt;
