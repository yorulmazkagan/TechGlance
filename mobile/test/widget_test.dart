import 'dart:convert';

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
