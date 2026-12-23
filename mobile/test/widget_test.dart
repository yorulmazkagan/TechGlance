import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:tech_glance/app_state.dart';
import 'package:tech_glance/main.dart';
import 'package:tech_glance/models.dart';
import 'package:tech_glance/screens/history_screen.dart';
import 'package:tech_glance/ui/format.dart';

const channel = MethodChannel('techglance/native');

final latest = jsonEncode({
  'v': 2,
  'generated_at': '2026-12-13T09:00:00Z',
  'status': 'ok',
  'model': 'gemini-3.5-flash-lite',
  'sources': [
    {'id': 'hn', 'name': 'Hacker News', 'ok': true, 'fail_count': 0, 'last_ok': '2026-12-13T09:00:00Z'}
  ],
  'quota': {'regular': 3},
  'items': [
    {
      'id': 'a1',
      'url': 'https://example.com/a',
      'title': 'CUDA 14 released',
      'summary': 'CUDA 14 yeni tile modeliyle geldi.',
      'details': ['bir', 'iki', 'üç'],
      'source': 'Hacker News',
      'also_in': ['Techmeme'],
      'category': 'hardware',
      'relevance': 80,
      'importance': 85,
      'published_at': '2026-12-13T08:00:00Z',
      'confidence': 'high',
      'ai': true
    }
  ]
});

void mockNative(Map<String, String?> files, Map<String, Object?> config) {
  TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger.setMockMethodCallHandler(channel, (call) async {
    switch (call.method) {
      case 'read':
        return files[(call.arguments as Map)['name']];
      case 'getConfig':
        return config;
      case 'status':
        return <String, Object?>{};
      case 'sync':
        return 'not_modified';
      case 'launchTab':
        return 0;
    }
    return null;
  });
}

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  setUp(() => SharedPreferences.setMockInitialValues({}));

  test('feed parses v2 latest.json', () {
    final feed = Feed.parse(latest)!;
    expect(feed.items.single.details.length, 3);
    expect(feed.items.single.alsoIn, ['Techmeme']);
    expect(feed.sources.single.ok, isTrue);
    expect(feed.quota['regular'], 3);
  });

  test('briefings and results parse', () {
    final b = Briefing.parseList(jsonEncode([
      {
        'date': '2026-12-13',
        'slot': 'morning',
        'fallback': false,
        'items': [
          {'id': 'x', 'title': 'T', 'what': 'W', 'why': 'Y', 'url': 'https://u'}
        ]
      }
    ]));
    expect(b.single.label, 'Sabah');
    final r = OnDemandResult.parseList(jsonEncode([
      {'request_id': 'r1', 'status': 'ok', 'title': 't', 'summary': 's', 'details': ['d'], 'received_at': 1}
    ]));
    expect(r.single.ok, isTrue);
  });

  test('turkish folding and relative time', () {
    expect(fold('İŞLEMCİ Güç'), 'islemci guc');
    final now = DateTime(2026, 12, 13, 12);
    expect(relativeTime(now.subtract(const Duration(minutes: 5)), now: now), '5 dk');
    expect(relativeTime(now.subtract(const Duration(days: 1, hours: 2)), now: now), 'dün');
  });

  test('important order lets newer stories rise', () {
    final now = DateTime(2026, 12, 23, 12);
    NewsItem item(int score, int hours) => NewsItem(
        id: '$score', url: '', title: 't', summary: 's', relevance: score, importance: score,
        publishedAt: now.subtract(Duration(hours: hours)));
    expect(item(80, 23).rank(now) < item(60, 1).rank(now), isTrue);
    expect(item(80, 2).rank(now) > item(60, 1).rank(now), isTrue);
    expect(item(50, -3).rank(now), 50);
  });

  test('weekly, taste and votes parse', () {
    final w = Weekly.parseList(jsonEncode([
      {'from': '2026-12-14', 'to': '2026-12-20', 'items': []},
      {
        'from': '2026-12-21',
        'to': '2026-12-27',
        'items': [
          {'id': 'x', 'title': 'T', 'what': 'W', 'why': 'Y', 'url': 'https://u', 'source': 's'}
        ]
      },
    ]));
    expect(w.first.to, '2026-12-27');
    expect(parseTaste('{"a": 5, "b": -100.0}')['a'], 5.0);
    expect(parseVotes('{"a": {"v": -1}}')['a'], -1);
  });

  testWidgets('disliking sinks the item and is undone by a second tap', (tester) async {
    mockNative({'latest.json': latest}, {'owner': 'me', 'token': 't', 'repo': 'techglance-feed'});
    final state = AppState();
    await tester.pumpWidget(TechGlanceApp(state: state));
    await tester.pumpAndSettle();
    final item = state.feed!.items.single;
    await tester.tap(find.byIcon(Icons.thumb_down_outlined).first);
    await tester.pumpAndSettle();
    expect(state.voteOf(item.id), -1);
    expect(state.rankOf(item, item.publishedAt!) < 0, isTrue);
    await tester.tap(find.byIcon(Icons.thumb_down).first);
    await tester.pumpAndSettle();
    expect(state.voteOf(item.id), 0);
  });

  testWidgets('shows setup when not configured', (tester) async {
    mockNative({}, {});
    await tester.pumpWidget(TechGlanceApp(state: AppState()));
    await tester.pumpAndSettle();
    expect(find.text('Sunucu bağlantısı yok'), findsOneWidget);
  });

  testWidgets('shows feed items when configured', (tester) async {
    mockNative({'latest.json': latest}, {'owner': 'me', 'token': 't', 'repo': 'techglance-feed'});
    await tester.pumpWidget(TechGlanceApp(state: AppState()));
    await tester.pumpAndSettle();
    expect(find.text('CUDA 14 yeni tile modeliyle geldi.'), findsWidgets);
  });
}
