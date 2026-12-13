import 'dart:convert';

import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'models.dart';
import 'native.dart';

class AppState extends ChangeNotifier {
  Feed? feed;
  List<Briefing> briefings = [];
  List<OnDemandResult> results = [];
  List<NewsItem> bookmarks = [];
  List<NewsItem>? archive;
  Map<String, dynamic> config = {};
  final Set<String> _read = {};
  bool syncing = false;
  bool loaded = false;

  static const _readKey = 'read_ids';
  static const _readCap = 3000;

  bool get configured =>
      '${config['owner'] ?? ''}'.isNotEmpty && '${config['token'] ?? ''}'.isNotEmpty;

  Future<void> init() async {
    final prefs = await SharedPreferences.getInstance();
    _read.addAll(prefs.getStringList(_readKey) ?? const []);
    Native.onFeedUpdated(() => load());
    await load();
  }

  Future<void> load() async {
    final texts = await Future.wait([
      Native.read('latest.json'),
      Native.read('briefings.json'),
      Native.read('results.json'),
      Native.read('bookmarks.json'),
    ]);
    config = await Native.config();
    feed = _safe(() => Feed.parse(texts[0]), feed);
    briefings = _safe(() => Briefing.parseList(texts[1]), briefings);
    results = _safe(() => OnDemandResult.parseList(texts[2]), results);
    bookmarks = _safe(() => parseItemMap(texts[3]), bookmarks)
      ..sort((a, b) => (b.publishedAt ?? DateTime(0)).compareTo(a.publishedAt ?? DateTime(0)));
    if (archive != null) await loadArchive();
    loaded = true;
    notifyListeners();
  }

  T _safe<T>(T Function() parse, T fallback) {
    try {
      return parse();
    } catch (e) {
      debugPrint('parse error: $e');
      return fallback;
    }
  }

  Future<void> loadArchive() async {
    final text = await Native.read('archive.json');
    archive = _safe<List<NewsItem>>(() => parseItemMap(text), archive ?? <NewsItem>[])
      ..sort((a, b) => (b.publishedAt ?? DateTime(0)).compareTo(a.publishedAt ?? DateTime(0)));
    notifyListeners();
  }

  Future<String> refresh() async {
    if (syncing) return 'busy';
    syncing = true;
    notifyListeners();
    try {
      final result = await Native.sync();
      await load();
      return result;
    } finally {
      syncing = false;
      notifyListeners();
    }
  }

  bool isStale() {
    final at = feed?.generatedAt;
    return at == null || DateTime.now().difference(at) > const Duration(minutes: 30);
  }

  bool isRead(String id) => _read.contains(id);

  Future<void> markRead(String id) async {
    if (!_read.add(id)) return;
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    final list = _read.toList();
    await prefs.setStringList(_readKey, list.length > _readCap ? list.sublist(list.length - _readCap) : list);
  }

  bool isBookmarked(String id) => bookmarks.any((b) => b.id == id);

  Future<bool> toggleBookmark(NewsItem item) async {
    final added = await Native.toggleBookmark(jsonEncode(item.toBookmark()));
    await load();
    return added;
  }

  OnDemandResult? resultFor(String itemId) {
    for (final r in results) {
      if (r.itemId == itemId && itemId.isNotEmpty) return r;
    }
    return null;
  }

  Future<void> saveConfig(Map<String, dynamic> values) async {
    await Native.setConfig(values);
    config = await Native.config();
    notifyListeners();
  }
}
