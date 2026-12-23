import 'package:flutter/material.dart';

import '../app_state.dart';
import '../models.dart';
import 'detail_sheet.dart';
import 'format.dart';
import 'vote_buttons.dart';

const accent = Color(0xFF448AFF);

class ItemTile extends StatelessWidget {
  const ItemTile({super.key, required this.item, required this.state});

  final NewsItem item;
  final AppState state;

  @override
  Widget build(BuildContext context) {
    final read = state.isRead(item.id);
    final theme = Theme.of(context);
    final meta = [
      if (item.importance >= 80) '●',
      item.source,
      relativeTime(item.publishedAt),
      if (item.alsoIn.isNotEmpty) '+${item.alsoIn.length} kaynak',
    ].where((s) => s.isNotEmpty).join(' · ');
    return InkWell(
      onTap: () => showDetail(context, item, state),
      onLongPress: () async {
        final added = await state.toggleBookmark(item);
        if (context.mounted) {
          ScaffoldMessenger.of(context).showSnackBar(
              SnackBar(content: Text(added ? 'Kaydedildi' : 'Kayıttan çıkarıldı'), duration: const Duration(seconds: 1)));
        }
      },
      child: Opacity(
        opacity: read ? 0.55 : 1,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(16, 4, 8, 12),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(children: [
                Expanded(
                  child: Text(meta,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: theme.textTheme.labelMedium?.copyWith(
                          color: item.importance >= 80 ? accent : Colors.white60)),
                ),
                if (state.isBookmarked(item.id)) const Icon(Icons.bookmark, size: 16, color: accent),
                VoteButtons(item: item, state: state),
              ]),
              const SizedBox(height: 4),
              Text(item.headline, style: theme.textTheme.bodyLarge?.copyWith(height: 1.3)),
              if (item.ai && item.summary != item.title) ...[
                const SizedBox(height: 4),
                Text(item.title,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: theme.textTheme.bodySmall?.copyWith(color: Colors.white38)),
              ],
            ],
          ),
        ),
      ),
    );
  }
}
