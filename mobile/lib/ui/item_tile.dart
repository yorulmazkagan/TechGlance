import 'package:flutter/material.dart';

import '../app_state.dart';
import '../models.dart';
import 'detail_sheet.dart';
import 'format.dart';
import 'theme.dart';
import 'vote_buttons.dart';

export 'theme.dart' show accent;

class ItemTile extends StatelessWidget {
  const ItemTile({super.key, required this.item, required this.state, this.lead = false});

  final NewsItem item;
  final AppState state;

  /// Akışın en üstündeki haber: neon çerçeveli ve büyük başlıklı.
  final bool lead;

  Future<void> _bookmark(BuildContext context) async {
    final added = await state.toggleBookmark(item);
    if (context.mounted) {
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(
          content: Text(added ? 'Kaydedildi' : 'Kayıttan çıkarıldı'), duration: const Duration(seconds: 1)));
    }
  }

  Widget _body(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final time = relativeTime(item.publishedAt);
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Row(children: [
        Flexible(
          child: Text(item.source,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: text.labelMedium?.copyWith(color: neonCore, fontWeight: FontWeight.w600)),
        ),
        if (time.isNotEmpty)
          Padding(padding: const EdgeInsets.only(left: 10), child: Text(time, style: text.labelMedium)),
        if (item.alsoIn.isNotEmpty)
          Padding(
            padding: const EdgeInsets.only(left: 10),
            child: Text('+${item.alsoIn.length} kaynak', style: text.labelMedium),
          ),
        const Spacer(),
        if (state.isBookmarked(item.id)) const Icon(Icons.bookmark, size: 16, color: neon),
        VoteButtons(item: item, state: state),
      ]),
      Text(item.headline,
          style: lead
              ? text.headlineSmall?.copyWith(fontSize: 22, height: 1.22)
              : text.bodyLarge?.copyWith(fontSize: 16)),
      if (item.ai && item.summary != item.title)
        Padding(
          padding: const EdgeInsets.only(top: 6),
          child: Text(item.title, maxLines: 1, overflow: TextOverflow.ellipsis, style: text.bodySmall),
        ),
    ]);
  }

  @override
  Widget build(BuildContext context) {
    final body = Opacity(opacity: state.isRead(item.id) ? 0.55 : 1, child: _body(context));
    if (lead) {
      return Padding(
        padding: const EdgeInsets.fromLTRB(16, 14, 16, 18),
        child: DecoratedBox(
          decoration: neonFrame(),
          child: Material(
            type: MaterialType.transparency,
            child: InkWell(
              borderRadius: BorderRadius.circular(22),
              onTap: () => showDetail(context, item, state),
              onLongPress: () => _bookmark(context),
              child: Padding(padding: const EdgeInsets.fromLTRB(18, 8, 10, 18), child: body),
            ),
          ),
        ),
      );
    }
    return InkWell(
      onTap: () => showDetail(context, item, state),
      onLongPress: () => _bookmark(context),
      child: Stack(children: [
        Padding(padding: const EdgeInsets.fromLTRB(32, 4, 8, 16), child: body),
        Positioned(left: 16, top: 14, bottom: 18, child: NeonTube(importance: item.importance)),
      ]),
    );
  }
}
