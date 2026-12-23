import 'package:flutter/material.dart';

import '../app_state.dart';
import '../models.dart';
import '../ui/links.dart';
import '../ui/theme.dart';

class BriefingScreen extends StatelessWidget {
  const BriefingScreen({super.key, required this.state});

  final AppState state;

  static String _day(String iso) => iso.length == 10 ? '${iso.substring(8)}.${iso.substring(5, 7)}' : iso;

  @override
  Widget build(BuildContext context) {
    final weeklies = state.weeklies;
    if (state.briefings.isEmpty && weeklies.isEmpty) {
      return const Center(
        child: Padding(
          padding: EdgeInsets.all(32),
          child: Text(
            'Günün en önemli 2 gelişmesi her gün 10:00 ve 22:00 civarında,\n'
            'haftanın en önemli 5 olayı pazar sabahı buraya sessizce eklenir.',
            textAlign: TextAlign.center,
            style: TextStyle(color: muted),
          ),
        ),
      );
    }
    // En yeni hafta özeti hep üstte durur; eskiler kendi tarihlerine yerleşir.
    final rest = <(String, Widget)>[
      for (final b in state.briefings)
        (
          '${b.date}${b.slot == 'morning' ? 'a' : 'b'}',
          _Card(title: '${b.label}, ${_day(b.date)}${b.fallback ? ' (yedek seçim)' : ''}', items: b.items),
        ),
      for (final w in weeklies.skip(1)) ('${w.to}c', _week(w)),
    ]..sort((a, b) => b.$1.compareTo(a.$1));
    return ListView(
      padding: const EdgeInsets.symmetric(vertical: 8),
      children: [if (weeklies.isNotEmpty) _week(weeklies.first), for (final (_, card) in rest) card],
    );
  }

  Widget _week(Weekly w) =>
      _Card(title: 'Haftanın özeti, ${_day(w.from)} – ${_day(w.to)}', items: w.items, weekly: true);
}

class _Card extends StatelessWidget {
  const _Card({required this.title, required this.items, this.weekly = false});

  final String title;
  final List<BriefingItem> items;
  final bool weekly;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Container(
      margin: const EdgeInsets.fromLTRB(16, 8, 16, 10),
      padding: const EdgeInsets.fromLTRB(18, 16, 18, 18),
      decoration: weekly ? neonFrame() : BoxDecoration(color: plum, borderRadius: BorderRadius.circular(16)),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(title, style: weekly ? theme.textTheme.titleLarge : theme.textTheme.labelLarge?.copyWith(color: muted)),
          for (final (index, item) in items.indexed)
            InkWell(
              onTap: () => openLink(context, item.url),
              child: Padding(
                padding: const EdgeInsets.only(top: 12),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(weekly ? '${index + 1}. ${item.title}' : item.title, style: theme.textTheme.titleMedium),
                    if (item.what.isNotEmpty) Padding(padding: const EdgeInsets.only(top: 4), child: Text(item.what)),
                    if (item.why.isNotEmpty)
                      Padding(
                        padding: const EdgeInsets.only(top: 4),
                        child: Text(item.why, style: const TextStyle(color: muted)),
                      ),
                  ],
                ),
              ),
            ),
        ],
      ),
    );
  }
}
