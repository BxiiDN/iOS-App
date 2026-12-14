// SPDX-License-Identifier: GPL-3.0-or-later

// iOS App's launcher bridge, inside iOS (part of idroid-installd).
//
// The Android launcher (app/src/.../IosApps.java, LauncherActivity.java) shows the user's
// iPhone apps as Android apps and opens one straight away, without the Home Screen. It talks
// to this daemon through files in /private/var/idroid/launcher (in the Android app's data, the
// root's private/var/idroid/launcher) and one byte on the quick-actions FIFO:
//
//   apps.json           written here: every user app LaunchServices knows (bundle identifier,
//                       name, versions, minimum iOS, executable, bundle and data container
//                       paths), and icons/BUNDLE_ID.png, each app's icon as a plain PNG.
//                       Written at the daemon's start, when the Home Screen is up, after every
//                       install or uninstall, and on 'R'.
//   open-request        written by Android: a bundle identifier. 'O' opens that app.
//                       The answer is open-result: "opened\nID" or "failed\nID\nreason".
//   uninstall-request   written by Android: a bundle identifier. 'U' uninstalls that app (a
//                       user app only) and answers uninstall-result like open-result.
//
// Only user apps (LaunchServices' "User" type: the ones the installer put in) are listed,
// opened or removed. A request is one bundle identifier of the characters an identifier may
// have; anything else is refused.
#import <CoreFoundation/CoreFoundation.h>
#import <Foundation/Foundation.h>
#import <ImageIO/ImageIO.h>
#include <dlfcn.h>
#include <limits.h>
#include <stdlib.h>

static NSString* const kLauncherDir = @"/private/var/idroid/launcher";

@protocol IOSAppWorkspace
- (NSArray*)allInstalledApplications;
- (BOOL)openApplicationWithBundleID:(NSString*)identifier;
- (BOOL)uninstallApplication:(NSString*)identifier withOptions:(NSDictionary*)options;
- (BOOL)applicationIsInstalled:(NSString*)bundleID;
- (BOOL)_LSPrivateRebuildApplicationDatabasesForSystemApps:(BOOL)system internal:(BOOL)internal user:(BOOL)user;
@end

static id<IOSAppWorkspace> launcherWorkspace(void) {
  static dispatch_once_t once;
  dispatch_once(&once, ^{
    dlopen("/System/Library/Frameworks/CoreServices.framework/CoreServices", RTLD_LAZY);
  });
  return (id<IOSAppWorkspace>)[NSClassFromString(@"LSApplicationWorkspace") defaultWorkspace];
}

// A value of an LSApplicationProxy by its property's name, or nil (a property this
// firmware does not have throws).
static id proxyValue(id proxy, NSString* key) {
  @try {
    return [proxy valueForKey:key];
  } @catch (NSException* e) {
    return nil;
  }
}

static NSString* stringOrNil(id v) {
  return [v isKindOfClass:NSString.class] && [(NSString*)v length] ? v : nil;
}

static NSString* urlPath(id v) {
  return [v isKindOfClass:NSURL.class] && [(NSURL*)v isFileURL] ? [(NSURL*)v path] : nil;
}

// A bundle identifier as Android sends it: letters, digits, '.', '-' and '_', at most 255.
static BOOL plausibleIdentifier(NSString* s) {
  if (s.length == 0 || s.length > 255) return NO;
  NSCharacterSet* bad = [[NSCharacterSet characterSetWithCharactersInString:
      @"abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.-_"] invertedSet];
  return [s rangeOfCharacterFromSet:bad].location == NSNotFound;
}

static BOOL writeWhole(NSString* path, NSData* data) {
  NSString* part = [path stringByAppendingString:@".part"];
  if (![data writeToFile:part atomically:NO]) return NO;
  return rename(part.fileSystemRepresentation, path.fileSystemRepresentation) == 0;
}

static void launcherAnswer(NSString* name, NSString* text) {
  [NSFileManager.defaultManager createDirectoryAtPath:kLauncherDir withIntermediateDirectories:YES
                                           attributes:nil error:nil];
  writeWhole([kLauncherDir stringByAppendingPathComponent:name], [text dataUsingEncoding:NSUTF8StringEncoding]);
}

// The request file's bundle identifier (and the file is gone), or nil.
static NSString* takeRequest(NSString* name) {
  NSString* path = [kLauncherDir stringByAppendingPathComponent:name];
  NSData* d = [NSData dataWithContentsOfFile:path];
  unlink(path.fileSystemRepresentation);
  if (!d || d.length > 512) return nil;
  NSString* s = [[NSString alloc] initWithData:d encoding:NSUTF8StringEncoding];
  s = [s stringByTrimmingCharactersInSet:NSCharacterSet.whitespaceAndNewlineCharacterSet];
  return plausibleIdentifier(s) ? s : nil;
}

// The installed user app's proxy with this identifier, or nil.
static id userAppProxy(NSString* ident) {
  for (id p in [launcherWorkspace() allInstalledApplications]) {
    if (![stringOrNil(proxyValue(p, @"bundleIdentifier")) isEqualToString:ident]) continue;
    return [stringOrNil(proxyValue(p, @"applicationType")) isEqualToString:@"User"] ? p : nil;
  }
  return nil;
}

// The biggest PNG among the icon files the Info.plist names (CFBundleIcons' primary icon,
// or the older CFBundleIconFiles / CFBundleIconFile), else the biggest AppIcon*.png.
static NSString* iconFile(NSString* bundle, NSDictionary* info) {
  NSMutableArray<NSString*>* names = [NSMutableArray array];
  id icons = info[@"CFBundleIcons"];
  id primary = [icons isKindOfClass:NSDictionary.class] ? icons[@"CFBundlePrimaryIcon"] : nil;
  id files = [primary isKindOfClass:NSDictionary.class] ? primary[@"CFBundleIconFiles"] : nil;
  if ([primary isKindOfClass:NSDictionary.class] && stringOrNil(primary[@"CFBundleIconName"]))
    [names addObject:primary[@"CFBundleIconName"]];
  if ([files isKindOfClass:NSArray.class]) [names addObjectsFromArray:files];
  if ([info[@"CFBundleIconFiles"] isKindOfClass:NSArray.class]) [names addObjectsFromArray:info[@"CFBundleIconFiles"]];
  if (stringOrNil(info[@"CFBundleIconFile"])) [names addObject:info[@"CFBundleIconFile"]];
  [names addObject:@"AppIcon"];
  NSArray* entries = [NSFileManager.defaultManager contentsOfDirectoryAtPath:bundle error:nil];
  NSString* best = nil;
  unsigned long long bestSize = 0;
  for (id name in names) {
    if (![name isKindOfClass:NSString.class] || ![(NSString*)name length]) continue;
    NSString* base = [(NSString*)name stringByDeletingPathExtension];
    for (NSString* e in entries) {
      if (![e hasPrefix:base] || ![e.pathExtension.lowercaseString isEqualToString:@"png"]) continue;
      NSString* full = [bundle stringByAppendingPathComponent:e];
      unsigned long long size = [[NSFileManager.defaultManager attributesOfItemAtPath:full error:nil] fileSize];
      if (size > bestSize) best = full, bestSize = size;
    }
    if (best) break;  // the first name that has files is the one meant
  }
  return best;
}

// The icon, decoded by ImageIO (which reads the optimized PNGs Xcode writes) and written
// again as a plain PNG that Android can read.
static BOOL writeIcon(NSString* from, NSString* to) {
  CGImageSourceRef src = CGImageSourceCreateWithURL((__bridge CFURLRef)[NSURL fileURLWithPath:from], NULL);
  if (!src) return NO;
  CGImageRef image = CGImageSourceCreateImageAtIndex(src, 0, NULL);
  CFRelease(src);
  if (!image) return NO;
  NSString* part = [to stringByAppendingString:@".part"];
  CGImageDestinationRef dst = CGImageDestinationCreateWithURL(
      (__bridge CFURLRef)[NSURL fileURLWithPath:part], CFSTR("public.png"), 1, NULL);
  BOOL ok = NO;
  if (dst) {
    CGImageDestinationAddImage(dst, image, NULL);
    ok = CGImageDestinationFinalize(dst);
    CFRelease(dst);
  }
  CGImageRelease(image);
  return ok && rename(part.fileSystemRepresentation, to.fileSystemRepresentation) == 0;
}

static void writeCatalog(void) {
  @autoreleasepool {
    NSFileManager* fm = NSFileManager.defaultManager;
    NSString* iconDir = [kLauncherDir stringByAppendingPathComponent:@"icons"];
    [fm createDirectoryAtPath:iconDir withIntermediateDirectories:YES attributes:nil error:nil];
    NSMutableArray* apps = [NSMutableArray array];
    NSMutableSet* listed = [NSMutableSet set];
    for (id p in [launcherWorkspace() allInstalledApplications]) {
      @autoreleasepool {
        if (![stringOrNil(proxyValue(p, @"applicationType")) isEqualToString:@"User"]) continue;
        NSString* ident = stringOrNil(proxyValue(p, @"bundleIdentifier"));
        NSString* bundle = urlPath(proxyValue(p, @"bundleURL"));
        if (!plausibleIdentifier(ident) || !bundle) continue;
        NSData* plist = [NSData dataWithContentsOfFile:[bundle stringByAppendingPathComponent:@"Info.plist"]];
        id info = plist ? [NSPropertyListSerialization propertyListWithData:plist options:0 format:NULL error:nil] : nil;
        if (![info isKindOfClass:NSDictionary.class]) info = @{};
        NSMutableDictionary* a = [NSMutableDictionary dictionary];
        a[@"id"] = ident;
        a[@"name"] = stringOrNil(proxyValue(p, @"localizedName")) ?: stringOrNil(info[@"CFBundleDisplayName"])
            ?: stringOrNil(info[@"CFBundleName"]) ?: ident;
        a[@"version"] = stringOrNil(proxyValue(p, @"shortVersionString")) ?: stringOrNil(info[@"CFBundleShortVersionString"]) ?: @"";
        a[@"build"] = stringOrNil(proxyValue(p, @"bundleVersion")) ?: stringOrNil(info[@"CFBundleVersion"]) ?: @"";
        a[@"minimumOS"] = stringOrNil(info[@"MinimumOSVersion"]) ?: @"";
        a[@"executable"] = stringOrNil(info[@"CFBundleExecutable"]) ?: @"";
        a[@"bundlePath"] = bundle;
        NSString* data = urlPath(proxyValue(p, @"dataContainerURL"));
        if (data) a[@"dataPath"] = data;
        NSString* icon = [iconDir stringByAppendingPathComponent:[ident stringByAppendingString:@".png"]];
        NSString* source = iconFile(bundle, info);
        if (source && writeIcon(source, icon)) a[@"icon"] = icon;
        [apps addObject:a];
        [listed addObject:[ident stringByAppendingString:@".png"]];
      }
    }
    // Icons of apps that are gone.
    for (NSString* e in [fm contentsOfDirectoryAtPath:iconDir error:nil])
      if ([e hasSuffix:@".png"] && ![listed containsObject:e]) [fm removeItemAtPath:[iconDir stringByAppendingPathComponent:e] error:nil];
    NSDictionary* catalog = @{@"generated": @((long long)NSDate.date.timeIntervalSince1970), @"apps": apps};
    NSData* json = [NSJSONSerialization dataWithJSONObject:catalog options:NSJSONWritingPrettyPrinted error:nil];
    if (json && writeWhole([kLauncherDir stringByAppendingPathComponent:@"apps.json"], json))
      NSLog(@"launcher catalog: %lu user apps", (unsigned long)apps.count);
  }
}

static void openRequested(void) {
  NSString* ident = takeRequest(@"open-request");
  if (!ident) { launcherAnswer(@"open-result", @"failed\n\nno valid request"); return; }
  if (!userAppProxy(ident)) {
    launcherAnswer(@"open-result", [NSString stringWithFormat:@"failed\n%@\nnot an installed user app", ident]);
    return;
  }
  BOOL ok = [launcherWorkspace() openApplicationWithBundleID:ident];
  NSLog(@"launcher: open %@: %d", ident, ok);
  launcherAnswer(@"open-result", ok ? [@"opened\n" stringByAppendingString:ident]
                                    : [NSString stringWithFormat:@"failed\n%@\nLaunchServices refused to open it", ident]);
}

// `path` resolved, if it is a direct child (a container's UUID directory) of `parent`.
static NSString* containerDirectory(NSString* path, NSString* parent) {
  char real[PATH_MAX], realParent[PATH_MAX];
  if (!path || !realpath(path.fileSystemRepresentation, real) || !realpath(parent.fileSystemRepresentation, realParent))
    return nil;
  NSString* r = @(real);
  return [r.stringByDeletingLastPathComponent isEqualToString:@(realParent)] &&
         [[NSUUID alloc] initWithUUIDString:r.lastPathComponent] ? r : nil;
}

static void uninstallRequested(void) {
  NSString* ident = takeRequest(@"uninstall-request");
  if (!ident) { launcherAnswer(@"uninstall-result", @"failed\n\nno valid request"); return; }
  id proxy = userAppProxy(ident);
  if (!proxy) {
    launcherAnswer(@"uninstall-result", [NSString stringWithFormat:@"failed\n%@\nnot an installed user app", ident]);
    return;
  }
  id<IOSAppWorkspace> ws = launcherWorkspace();
  NSString* bundle = urlPath(proxyValue(proxy, @"bundleURL"));
  NSString* data = urlPath(proxyValue(proxy, @"dataContainerURL"));
  BOOL asked = [(id)ws respondsToSelector:@selector(uninstallApplication:withOptions:)] &&
               [ws uninstallApplication:ident withOptions:nil];
  NSLog(@"launcher: uninstall %@ through installd: %d", ident, asked);
  if ([ws applicationIsInstalled:ident]) {
    // installd did not take it (the installer put it into containers itself, guest/installer):
    // the bundle container and the data container go, and LaunchServices' database is rebuilt
    // from what installd reports, as the install does.
    NSString* bundleDir = containerDirectory(bundle.stringByDeletingLastPathComponent,
                                             @"/private/var/containers/Bundle/Application");
    NSString* dataDir = containerDirectory(data, @"/private/var/mobile/Containers/Data/Application");
    NSError* err = nil;
    if (bundleDir && ![NSFileManager.defaultManager removeItemAtPath:bundleDir error:&err])
      NSLog(@"launcher: cannot remove %@: %@", bundleDir, err);
    if (dataDir && ![NSFileManager.defaultManager removeItemAtPath:dataDir error:&err])
      NSLog(@"launcher: cannot remove %@: %@", dataDir, err);
    [ws _LSPrivateRebuildApplicationDatabasesForSystemApps:YES internal:NO user:NO];
  }
  BOOL gone = ![ws applicationIsInstalled:ident];
  writeCatalog();
  launcherAnswer(@"uninstall-result", gone ? [@"uninstalled\n" stringByAppendingString:ident]
                                           : [NSString stringWithFormat:@"failed\n%@\nit is still installed", ident]);
}

// Settings at the Apple Account pane (the firmware's own sign-in), else Settings itself.
static void openAppleAccount(void) {
  id<IOSAppWorkspace> ws = launcherWorkspace();
  NSURL* url = [NSURL URLWithString:@"prefs:root=APPLE_ACCOUNT"];
  BOOL ok = [(id)ws respondsToSelector:@selector(openSensitiveURL:withOptions:)] &&
            [(id)ws openSensitiveURL:url withOptions:@{}];
  if (!ok) ok = [ws openApplicationWithBundleID:@"com.apple.Preferences"];
  NSLog(@"launcher: Apple Account settings: %d", ok);
}
