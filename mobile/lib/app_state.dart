import 'dart:convert';

import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'models.dart';
import 'native.dart';

List<NewsItem> parseArchive(String? text) => parseItemMap(text)
  ..sort((a, b) => (b.publishedAt ?? DateTime(0)).compareTo(a.publishedAt ?? DateTime(0)));

class AppState extends ChangeNotifier {
  Feed? feed;
  List<Briefing> briefings = [];
  List<Weekly> weeklies = [];
  Map<String, double> taste = {};
  Map<String, int> votes = {};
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

  Future<void> init({void Function(int)? onOpenTab}) async {
    final prefs = await SharedPreferences.getInstance();
    _read.addAll(prefs.getStringList(_readKey) ?? const []);
    Native.listen(onFeedUpdated: load, onOpenTab: onOpenTab ?? (_) {});
    await load();
  }

  Future<void> load() async {
    final texts = await Future.wait([
      Native.read('latest.json'),
      Native.read('briefings.json'),
      Native.read('results.json'),
      Native.read('bookmarks.json'),
      Native.read('weeklies.json'),
      Native.read('taste.json'),
      Native.read('votes.json'),
    ]);
    config = await Native.config();
    feed = _safe(() => Feed.parse(texts[0]), feed);
    briefings = _safe(() => Briefing.parseList(texts[1]), briefings);
    results = _safe(() => OnDemandResult.parseList(texts[2]), results);
    bookmarks = _safe(() => parseItemMap(texts[3]), bookmarks)
      ..sort((a, b) => (b.publishedAt ?? DateTime(0)).compareTo(a.publishedAt ?? DateTime(0)));
    weeklies = _safe(() => Weekly.parseList(texts[4]), weeklies);
    taste = _safe(() => parseTaste(texts[5]), taste);
    votes = _safe(() => parseVotes(texts[6]), votes);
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
    try {
      // 30 günlük arşiv birkaç MB olabiliyor; büyükse arayüzü dondurmamak için ayrı iş parçacığında çözülür.
      archive = (text?.length ?? 0) > 200000 ? await compute(parseArchive, text) : parseArchive(text);
    } catch (e) {
      debugPrint('archive: $e');
      archive ??= [];
    }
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

  int voteOf(String id) => votes[id] ?? 0;

  double rankOf(NewsItem item, DateTime now) => item.rank(now) + (taste[item.id] ?? 0);

  /// Aynı düğmeye ikinci kez basmak oyu geri alır. Beğenilmeyen haber hemen alta iner; benzer haberlerin
  /// yeni sırası liste parmağın altından kaymasın diye bir sonraki yenilemede uygulanır.
  Future<void> vote(NewsItem item, int value) async {
    final next = voteOf(item.id) == value ? 0 : value;
    if (next == 0) {
      votes.remove(item.id);
    } else {
      votes[item.id] = next;
    }
    if (next < 0) {
      taste[item.id] = -100;
    } else if ((taste[item.id] ?? 0) <= -100) {
      taste.remove(item.id);
    }
    notifyListeners();
    await Native.vote(jsonEncode(item.toBookmark()), next);
  }

  Future<void> resetVotes() async {
    await Native.resetVotes();
    await load();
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
