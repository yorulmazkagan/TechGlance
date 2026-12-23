import 'package:flutter/material.dart';

import '../app_state.dart';
import '../models.dart';
import '../native.dart';
import 'format.dart';
import 'links.dart';
import 'theme.dart';
import 'vote_buttons.dart';

Future<void> showDetail(BuildContext context, NewsItem item, AppState state) {
  state.markRead(item.id);
  return showModalBottomSheet<void>(
    context: context,
    isScrollControlled: true,
    showDragHandle: true,
    builder: (_) => DraggableScrollableSheet(
      expand: false,
      initialChildSize: 0.6,
      maxChildSize: 0.95,
      builder: (context, scroll) => ListenableBuilder(
        listenable: state,
        builder: (context, _) => _Detail(item: item, state: state, scroll: scroll),
      ),
    ),
  );
}

class _Detail extends StatelessWidget {
  const _Detail({required this.item, required this.state, required this.scroll});

  final NewsItem item;
  final AppState state;
  final ScrollController scroll;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final deep = state.resultFor(item.id);
    final details = item.details.isNotEmpty ? item.details : (deep?.details ?? const <String>[]);
    final bookmarked = state.isBookmarked(item.id);
    return ListView(
      controller: scroll,
      padding: const EdgeInsets.fromLTRB(20, 0, 20, 32),
      children: [
        Text(
          [item.source, categoryLabel(item.category), relativeTime(item.publishedAt)]
              .where((s) => s.isNotEmpty)
              .join('   '),
          style: theme.textTheme.labelMedium?.copyWith(color: neonCore),
        ),
        const SizedBox(height: 8),
        Text(item.headline, style: theme.textTheme.headlineSmall?.copyWith(height: 1.25)),
        const SizedBox(height: 12),
        if (item.ai && item.summary != item.title) Text(item.title, style: theme.textTheme.bodySmall),
        if (!item.ai)
          Padding(
            padding: const EdgeInsets.only(top: 8),
            child: Text('Özet henüz hazır değil; sonraki çalışmada denenecek.',
                style: theme.textTheme.bodySmall?.copyWith(color: muted)),
          ),
        if (item.confidence == 'low' && item.ai)
          Padding(
            padding: const EdgeInsets.only(top: 8),
            child: Text('Kaynak metin kısaydı; özet başlığa dayanıyor.',
                style: theme.textTheme.bodySmall?.copyWith(color: muted)),
          ),
        if (details.isNotEmpty) ...[
          const SizedBox(height: 16),
          for (final d in details)
            Padding(
              padding: const EdgeInsets.only(bottom: 8),
              child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Container(
                  width: 3,
                  height: 18,
                  margin: const EdgeInsets.only(right: 12, top: 2),
                  decoration: BoxDecoration(color: neon, borderRadius: BorderRadius.circular(3)),
                ),
                Expanded(child: Text(d, style: theme.textTheme.bodyMedium?.copyWith(height: 1.4))),
              ]),
            ),
        ],
        if (item.alsoIn.isNotEmpty) ...[
          const SizedBox(height: 8),
          Text('Ayrıca: ${item.alsoIn.join(', ')}',
              style: theme.textTheme.bodySmall?.copyWith(color: muted)),
        ],
        const SizedBox(height: 12),
        Row(children: [
          Expanded(
            child: Text('Bu tür haberleri görmek ister misin?',
                style: theme.textTheme.bodySmall?.copyWith(color: muted)),
          ),
          VoteButtons(item: item, state: state, size: 22),
        ]),
        const SizedBox(height: 12),
        Wrap(spacing: 8, runSpacing: 8, children: [
          FilledButton.icon(
            onPressed: () => openLink(context, item.url),
            icon: const Icon(Icons.open_in_new, size: 18),
            label: const Text('Kaynağı aç'),
          ),
          OutlinedButton.icon(
            onPressed: () => state.toggleBookmark(item),
            icon: Icon(bookmarked ? Icons.bookmark : Icons.bookmark_border, size: 18),
            label: Text(bookmarked ? 'Kayıtlı' : 'Sonra oku'),
          ),
          if (details.isEmpty)
            OutlinedButton.icon(
              onPressed: () async {
                await Native.request('deep', url: item.url, itemId: item.id);
                if (context.mounted) toast(context, 'Derin özet istendi, yaklaşık 1 dk içinde bildirim gelir');
              },
              icon: const Icon(Icons.auto_awesome, size: 18),
              label: const Text('Derin özet'),
            ),
          OutlinedButton.icon(
            onPressed: () => Native.share('${item.headline}\n${item.url}'),
            icon: const Icon(Icons.share, size: 18),
            label: const Text('Paylaş'),
          ),
        ]),
      ],
    );
  }
}
