import 'package:flutter/material.dart';

import '../app_state.dart';
import '../models.dart';
import '../native.dart';
import '../ui/format.dart';
import '../ui/item_tile.dart';
import '../ui/links.dart';

class FeedScreen extends StatefulWidget {
  const FeedScreen({super.key, required this.state, required this.openSettings});

  final AppState state;
  final VoidCallback openSettings;

  @override
  State<FeedScreen> createState() => _FeedScreenState();
}

class _FeedScreenState extends State<FeedScreen> {
  bool byScore = true;
  bool unreadOnly = false;
  String? category;

  List<NewsItem> _visible(List<NewsItem> items) {
    final s = widget.state;
    final list = items
        .where((i) => category == null || i.category == category)
        .where((i) => !unreadOnly || !s.isRead(i.id))
        .toList();
    if (byScore) {
      final dayAgo = DateTime.now().subtract(const Duration(hours: 24));
      list.sort((a, b) {
        final ar = (a.publishedAt ?? DateTime(0)).isAfter(dayAgo);
        final br = (b.publishedAt ?? DateTime(0)).isAfter(dayAgo);
        if (ar != br) return ar ? -1 : 1;
        return b.score.compareTo(a.score);
      });
    } else {
      list.sort((a, b) => (b.publishedAt ?? DateTime(0)).compareTo(a.publishedAt ?? DateTime(0)));
    }
    return list;
  }

  Future<void> _refresh() async {
    final result = await widget.state.refresh();
    if (mounted && result != 'updated') toast(context, syncMessage(result));
  }

  @override
  Widget build(BuildContext context) {
    final s = widget.state;
    final feed = s.feed;
    if (s.loaded && !s.configured) return _Setup(openSettings: widget.openSettings);
    final items = _visible(feed?.items ?? const []);
    final categories = {for (final i in feed?.items ?? const <NewsItem>[]) i.category}.toList()..sort();
    return RefreshIndicator(
      onRefresh: _refresh,
      child: CustomScrollView(
        slivers: [
          SliverToBoxAdapter(child: _Header(state: s)),
          SliverToBoxAdapter(
            child: SingleChildScrollView(
              scrollDirection: Axis.horizontal,
              padding: const EdgeInsets.symmetric(horizontal: 12),
              child: Row(children: [
                ChoiceChip(
                  label: Text(byScore ? 'Önemli' : 'En yeni'),
                  selected: true,
                  onSelected: (_) => setState(() => byScore = !byScore),
                ),
                const SizedBox(width: 6),
                FilterChip(
                  label: const Text('Okunmamış'),
                  selected: unreadOnly,
                  onSelected: (v) => setState(() => unreadOnly = v),
                ),
                for (final c in categories) ...[
                  const SizedBox(width: 6),
                  FilterChip(
                    label: Text(categoryLabel(c)),
                    selected: category == c,
                    onSelected: (v) => setState(() => category = v ? c : null),
                  ),
                ],
              ]),
            ),
          ),
          if (items.isEmpty)
            SliverFillRemaining(
              hasScrollBody: false,
              child: Center(
                child: Text(
                  feed == null ? 'Henüz haber yok. Aşağı çekerek yenile.' : 'Bu filtreye uyan haber yok.',
                  style: const TextStyle(color: Colors.white54),
                ),
              ),
            )
          else
            SliverList.separated(
              itemCount: items.length,
              itemBuilder: (_, i) => ItemTile(item: items[i], state: s),
              separatorBuilder: (_, __) => const Divider(height: 1, color: Color(0xFF1E1E1E)),
            ),
        ],
      ),
    );
  }
}

class _Header extends StatelessWidget {
  const _Header({required this.state});

  final AppState state;

  @override
  Widget build(BuildContext context) {
    final feed = state.feed;
    final at = feed?.generatedAt;
    final parts = <String>[
      if (at != null) 'Güncellendi: ${ago(at)}' else 'Henüz eşitlenmedi',
      if (feed != null) '${feed.items.length} haber',
    ];
    final warn = switch (feed?.status) {
      'degraded' => 'Son çalışmada bazı özetler alınamadı',
      'no_ai' => 'Sunucuda Gemini anahtarı yok',
      _ => null,
    };
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 4, 16, 8),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Row(children: [
          Expanded(
            child: Text(parts.join(' · '),
                style: const TextStyle(color: Colors.white54, fontSize: 13)),
          ),
          if (state.syncing) const SizedBox(width: 14, height: 14, child: CircularProgressIndicator(strokeWidth: 2)),
          IconButton(
            tooltip: 'Sunucuyu şimdi çalıştır',
            icon: const Icon(Icons.bolt, size: 20),
            onPressed: () async {
              await Native.request('refresh');
              if (context.mounted) toast(context, 'Sunucu çalıştırıldı, 1–2 dk içinde güncellenir');
            },
          ),
        ]),
        if (warn != null) Text(warn, style: const TextStyle(color: Colors.orangeAccent, fontSize: 13)),
      ]),
    );
  }
}

class _Setup extends StatelessWidget {
  const _Setup({required this.openSettings});

  final VoidCallback openSettings;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(32),
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          const Icon(Icons.settings_input_antenna, size: 48, color: accent),
          const SizedBox(height: 16),
          const Text('Sunucu bağlantısı yok', style: TextStyle(fontSize: 18)),
          const SizedBox(height: 8),
          const Text(
            'GitHub kullanıcı adını, techglance-feed repo adını ve token\'ı girince haberler gelmeye başlar.',
            textAlign: TextAlign.center,
            style: TextStyle(color: Colors.white60),
          ),
          const SizedBox(height: 20),
          FilledButton(onPressed: openSettings, child: const Text('Ayarları aç')),
        ]),
      ),
    );
  }
}
