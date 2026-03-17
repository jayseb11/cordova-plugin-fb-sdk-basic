//
//  FacebookSDKPlugin.h
//  Custom Cordova Facebook SDK Plugin
//
//  Login, Events, and IDFA Tracking only.
//

#import <Foundation/Foundation.h>
#import <FBSDKCoreKit/FBSDKCoreKit.h>
#import <FBSDKLoginKit/FBSDKLoginKit.h>
#import <Cordova/CDV.h>
#import "AppDelegate.h"

@interface FacebookSDKPlugin : CDVPlugin

// Configuration
- (void)getApplicationId:(CDVInvokedUrlCommand *)command;
- (void)setApplicationId:(CDVInvokedUrlCommand *)command;
- (void)setClientToken:(CDVInvokedUrlCommand *)command;

// Login
- (void)login:(CDVInvokedUrlCommand *)command;
- (void)loginWithLimitedTracking:(CDVInvokedUrlCommand *)command;
- (void)logout:(CDVInvokedUrlCommand *)command;
- (void)getAccessToken:(CDVInvokedUrlCommand *)command;
- (void)getCurrentProfile:(CDVInvokedUrlCommand *)command;
- (void)getLoginStatus:(CDVInvokedUrlCommand *)command;

// Events & Analytics
- (void)logEvent:(CDVInvokedUrlCommand *)command;
- (void)logPurchase:(CDVInvokedUrlCommand *)command;
- (void)activateApp:(CDVInvokedUrlCommand *)command;

// Tracking & Privacy
- (void)setAutoLogAppEventsEnabled:(CDVInvokedUrlCommand *)command;
- (void)setAdvertiserTrackingEnabled:(CDVInvokedUrlCommand *)command;
- (void)setAdvertiserIDCollectionEnabled:(CDVInvokedUrlCommand *)command;
- (void)setDataProcessingOptions:(CDVInvokedUrlCommand *)command;

@end
