import 'package:flutter/services.dart';

class Native {
  static const _ch = MethodChannel('techglance/native');

  static void listen({required void Function() onFeedUpdated, required void Function(int) onOpenTab}) {
    _ch.setMethodCallHandler((call) async {
      if (call.method == 'feedUpdated') onFeedUpdated();
      if (call.method == 'openTab') onOpenTab(call.arguments as int? ?? 0);
    });
  }

  static Future<int> launchTab() async => await _ch.invokeMethod<int>('launchTab') ?? 0;

  static Future<String?> read(String name) => _ch.invokeMethod<String>('read', {'name': name});

  static Future<Map<String, dynamic>> config() async =>
      Map<String, dynamic>.from(await _ch.invokeMethod<Map>('getConfig') ?? {});

  static Future<void> setConfig(Map<String, dynamic> values) => _ch.invokeMethod('setConfig', values);

  static Future<Map<String, dynamic>> status() async =>
      Map<String, dynamic>.from(await _ch.invokeMethod<Map>('status') ?? {});

  static Future<String> sync() async => await _ch.invokeMethod<String>('sync') ?? 'error';

  static Future<String> request(String kind, {String url = '', String itemId = ''}) async =>
      await _ch.invokeMethod<String>('request', {'kind': kind, 'url': url, 'itemId': itemId}) ?? '';

  static Future<bool> toggleBookmark(String itemJson) async =>
      await _ch.invokeMethod<bool>('toggleBookmark', {'item': itemJson}) ?? false;

  static Future<void> vote(String itemJson, int value) =>
      _ch.invokeMethod('vote', {'item': itemJson, 'value': value});
  static Future<void> resetVotes() => _ch.invokeMethod('resetVotes');

  static Future<String> testConnection() async => await _ch.invokeMethod<String>('testConnection') ?? '?';

  static Future<Map<String, dynamic>?> latestRelease() async {
    final r = await _ch.invokeMethod<Map>('latestRelease');
    return r == null ? null : Map<String, dynamic>.from(r);
  }

  static Future<void> share(String text) => _ch.invokeMethod('share', {'text': text});
  static Future<void> openAutostart() => _ch.invokeMethod('openAutostart');
  static Future<void> openAppSettings() => _ch.invokeMethod('openAppSettings');
  static Future<void> openNotificationSettings() => _ch.invokeMethod('openNotificationSettings');
}
