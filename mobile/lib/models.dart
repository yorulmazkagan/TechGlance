import 'dart:convert';

List<String> _strings(Object? value) =>
    value is List ? value.map((e) => e.toString()).toList() : const [];

int _int(Object? value) => value is num ? value.toInt() : int.tryParse('$value') ?? 0;

DateTime? _date(Object? value) =>
    value is String && value.isNotEmpty ? DateTime.tryParse(value)?.toLocal() : null;

class NewsItem {
  NewsItem({
    required this.id,
    required this.url,
    required this.title,
    required this.summary,
    this.details = const [],
    this.source = '',
    this.alsoIn = const [],
    this.category = 'other',
    this.relevance = 0,
    this.importance = 0,
    this.publishedAt,
    this.confidence = 'low',
    this.ai = false,
    this.tags = const [],
  });

  final String id;
  final String url;
  final String title;
  final String summary;
  final List<String> details;
  final String source;
  final List<String> alsoIn;
  final String category;
  final int relevance;
  final int importance;
  final DateTime? publishedAt;
  final String confidence;
  final bool ai;
  final List<String> tags;

  double get score => 0.4 * relevance + 0.6 * importance;

  /// "Önemli" sıralaması. Haber eskidikçe saat başına 1,5 puan düşer.
  /// Widget'taki Store.rank ile aynı formül olmalı; yoksa ikisi farklı haber gösterir.
  double rank(DateTime now) {
    final minutes = now.difference(publishedAt ?? now).inMinutes;
    return score - 1.5 * (minutes < 0 ? 0 : minutes) / 60;
  }

  String get headline => summary.isNotEmpty ? summary : title;

  factory NewsItem.fromJson(Map<String, dynamic> j) => NewsItem(
        id: '${j['id'] ?? ''}',
        url: '${j['url'] ?? ''}',
        title: '${j['title'] ?? ''}',
        summary: '${j['summary'] ?? ''}',
        details: _strings(j['details']),
        source: '${j['source'] ?? ''}',
        alsoIn: _strings(j['also_in']),
        category: '${j['category'] ?? 'other'}',
        relevance: _int(j['relevance']),
        importance: _int(j['importance']),
        publishedAt: _date(j['published_at']),
        confidence: '${j['confidence'] ?? 'low'}',
        ai: j['ai'] == true,
        tags: _strings(j['tags']),
      );

  Map<String, dynamic> toBookmark() => {
        'id': id,
        'url': url,
        'title': title,
        'summary': summary,
        'details': details,
        'source': source,
        'category': category,
        'importance': importance,
        'relevance': relevance,
        'published_at': publishedAt?.toUtc().toIso8601String(),
        'ai': ai,
        'tags': tags,
      };
}

class SourceHealth {
  SourceHealth(this.id, this.name, this.ok, this.failCount, this.lastOk);
  final String id;
  final String name;
  final bool ok;
  final int failCount;
  final DateTime? lastOk;

  factory SourceHealth.fromJson(Map<String, dynamic> j) => SourceHealth(
      '${j['id']}', '${j['name']}', j['ok'] == true, _int(j['fail_count']), _date(j['last_ok']));
}

class Feed {
  Feed({
    required this.generatedAt,
    required this.status,
    required this.model,
    required this.sources,
    required this.quota,
    required this.items,
  });

  final DateTime? generatedAt;
  final String status;
  final String? model;
  final List<SourceHealth> sources;
  final Map<String, int> quota;
  final List<NewsItem> items;

  static Feed? parse(String? text) {
    if (text == null || text.isEmpty) return null;
    final j = jsonDecode(text) as Map<String, dynamic>;
    final quota = <String, int>{};
    (j['quota'] as Map<String, dynamic>? ?? {}).forEach((k, v) => quota[k] = _int(v));
    return Feed(
      generatedAt: _date(j['generated_at']),
      status: '${j['status'] ?? 'ok'}',
      model: j['model'] as String?,
      sources: [
        for (final s in (j['sources'] as List? ?? const []))
          SourceHealth.fromJson(s as Map<String, dynamic>)
      ],
      quota: quota,
      items: [
        for (final i in (j['items'] as List? ?? const []))
          NewsItem.fromJson(i as Map<String, dynamic>)
      ],
    );
  }
}

class BriefingItem {
  BriefingItem(this.id, this.title, this.what, this.why, this.url, this.source);
  final String id;
  final String title;
  final String what;
  final String why;
  final String url;
  final String source;

  factory BriefingItem.fromJson(Map<String, dynamic> j) => BriefingItem('${j['id'] ?? ''}',
      '${j['title'] ?? ''}', '${j['what'] ?? ''}', '${j['why'] ?? ''}', '${j['url'] ?? ''}', '${j['source'] ?? ''}');
}

class Briefing {
  Briefing(this.date, this.slot, this.fallback, this.items);
  final String date;
  final String slot;
  final bool fallback;
  final List<BriefingItem> items;

  String get label => slot == 'morning' ? 'Sabah' : 'Akşam';

  static List<Briefing> parseList(String? text) {
    if (text == null || text.isEmpty) return [];
    return [
      for (final b in jsonDecode(text) as List)
        Briefing(
          '${b['date'] ?? ''}',
          '${b['slot'] ?? ''}',
          b['fallback'] == true,
          [for (final i in (b['items'] as List? ?? const [])) BriefingItem.fromJson(i as Map<String, dynamic>)],
        )
    ];
  }
}

class Weekly {
  Weekly(this.from, this.to, this.items);
  final String from;
  final String to;
  final List<BriefingItem> items;

  static List<Weekly> parseList(String? text) {
    if (text == null || text.isEmpty) return [];
    return [
      for (final w in jsonDecode(text) as List)
        Weekly('${w['from'] ?? ''}', '${w['to'] ?? ''}',
            [for (final i in (w['items'] as List? ?? const [])) BriefingItem.fromJson(i as Map<String, dynamic>)])
    ]..sort((a, b) => b.to.compareTo(a.to));
  }
}

Map<String, double> parseTaste(String? text) => text == null || text.isEmpty
    ? {}
    : (jsonDecode(text) as Map<String, dynamic>).map((k, v) => MapEntry(k, (v as num).toDouble()));

Map<String, int> parseVotes(String? text) => text == null || text.isEmpty
    ? {}
    : (jsonDecode(text) as Map<String, dynamic>).map((k, v) => MapEntry(k, _int((v as Map)['v'])));

class OnDemandResult {
  OnDemandResult(this.requestId, this.itemId, this.url, this.ok, this.title, this.summary, this.details,
      this.error, this.receivedAt);
  final String requestId;
  final String itemId;
  final String url;
  final bool ok;
  final String title;
  final String summary;
  final List<String> details;
  final String error;
  final DateTime? receivedAt;

  static List<OnDemandResult> parseList(String? text) {
    if (text == null || text.isEmpty) return [];
    return [
      for (final r in jsonDecode(text) as List)
        OnDemandResult(
          '${r['request_id'] ?? ''}',
          '${r['item_id'] ?? ''}',
          '${r['url'] ?? ''}',
          r['status'] == 'ok',
          '${r['title'] ?? ''}',
          '${r['summary'] ?? ''}',
          _strings(r['details']),
          '${r['error'] ?? ''}',
          r['received_at'] is num
              ? DateTime.fromMillisecondsSinceEpoch((r['received_at'] as num).toInt())
              : null,
        )
    ];
  }
}

List<NewsItem> parseItemMap(String? text) {
  if (text == null || text.isEmpty) return [];
  final map = jsonDecode(text) as Map<String, dynamic>;
  return [for (final v in map.values) NewsItem.fromJson(v as Map<String, dynamic>)];
}
