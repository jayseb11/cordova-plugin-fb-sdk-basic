var exec = require('cordova/exec')

var SERVICE_NAME = 'FacebookSDKPlugin'

// Configuration

exports.getApplicationId = function (s, f) {
  exec(s, f, SERVICE_NAME, 'getApplicationId', [])
}

exports.setApplicationId = function (appId, s, f) {
  exec(s, f, SERVICE_NAME, 'setApplicationId', [appId])
}

exports.setClientToken = function (clientToken, s, f) {
  exec(s, f, SERVICE_NAME, 'setClientToken', [clientToken])
}

// Login

exports.login = function (permissions, s, f) {
  exec(s, f, SERVICE_NAME, 'login', permissions)
}

exports.loginWithLimitedTracking = function (permissions, nonce, s, f) {
  if (!nonce) {
    exec(s, f, SERVICE_NAME, 'loginWithLimitedTracking', [permissions])
  } else {
    exec(s, f, SERVICE_NAME, 'loginWithLimitedTracking', [permissions, nonce])
  }
}

exports.logout = function (s, f) {
  exec(s, f, SERVICE_NAME, 'logout', [])
}

exports.getAccessToken = function (s, f) {
  exec(s, f, SERVICE_NAME, 'getAccessToken', [])
}

exports.getCurrentProfile = function (s, f) {
  exec(s, f, SERVICE_NAME, 'getCurrentProfile', [])
}

exports.getLoginStatus = function (force, s, f) {
  if (typeof force === 'function') {
    s = force;
    f = s;
    force = false;
  }
  exec(s, f, SERVICE_NAME, 'getLoginStatus', [force])
}

// Events & Analytics

exports.logEvent = function (name, params, valueToSum, s, f) {
  // Prevent NSNulls getting into iOS, messes up our [command.argument count]
  if (!params && !valueToSum) {
    exec(s, f, SERVICE_NAME, 'logEvent', [name])
  } else if (params && !valueToSum) {
    exec(s, f, SERVICE_NAME, 'logEvent', [name, params])
  } else if (params && valueToSum) {
    exec(s, f, SERVICE_NAME, 'logEvent', [name, params, valueToSum])
  } else {
    f('Invalid arguments')
  }
}

exports.logPurchase = function (value, currency, params, s, f) {
  if (typeof params === 'function') {
    s = params;
    f = s;
    params = undefined;
  }
  if (!params) {
    exec(s, f, SERVICE_NAME, 'logPurchase', [value, currency])
  } else {
    exec(s, f, SERVICE_NAME, 'logPurchase', [value, currency, params])
  }
}

exports.activateApp = function (s, f) {
  exec(s, f, SERVICE_NAME, 'activateApp', [])
}

// Tracking & Privacy

exports.setAutoLogAppEventsEnabled = function (enabled, s, f) {
  exec(s, f, SERVICE_NAME, 'setAutoLogAppEventsEnabled', [enabled]);
}

exports.setAdvertiserTrackingEnabled = function (enabled, s, f) {
  exec(s, f, SERVICE_NAME, 'setAdvertiserTrackingEnabled', [enabled]);
}

exports.setAdvertiserIDCollectionEnabled = function (enabled, s, f) {
  exec(s, f, SERVICE_NAME, 'setAdvertiserIDCollectionEnabled', [enabled]);
}

exports.setDataProcessingOptions = function (options, country, state, s, f) {
  if (!(country >= 0 && state >= 0)) {
    exec(s, f, SERVICE_NAME, 'setDataProcessingOptions', [options]);
  } else {
    exec(s, f, SERVICE_NAME, 'setDataProcessingOptions', [options, country, state]);
  }
}
