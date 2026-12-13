import 'package:flutter/material.dart';

import '../app_state.dart';
import '../ui/links.dart';

class BriefingScreen extends StatelessWidget {
  const BriefingScreen({super.key, required this.state});

  final AppState state;

  @override
  Widget build(BuildContext context) {
    final list = state.briefings;
    if (list.isEmpty) {
      return const Center(
        child: Padding(
          padding: EdgeInsets.all(32),
          child: Text(
            'Brifingler her gün 10:00 ve 22:00 civarında gelir.\nGünün en önemli 2 gelişmesi burada birikir.',
            textAlign: TextAlign.center,
            style: TextStyle(color: Colors.white60),
          ),
        ),
      );
    }
    final theme = Theme.of(context);
    return ListView.builder(
      padding: const EdgeInsets.symmetric(vertical: 8),
      itemCount: list.length,
      itemBuilder: (context, i) {
        final b = list[i];
        final date = b.date.length == 10 ? '${b.date.substring(8)}.${b.date.substring(5, 7)}' : b.date;
        return Card(
          color: const Color(0xFF111111),
          margin: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text('${b.label} · $date${b.fallback ? ' · yedek seçim' : ''}',
                  style: theme.textTheme.labelLarge?.copyWith(color: Colors.white60)),
              for (final item in b.items)
                InkWell(
                  onTap: () => openLink(context, item.url),
                  child: Padding(
                    padding: const EdgeInsets.only(top: 12),
                    child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                      Text(item.title, style: theme.textTheme.titleMedium),
                      if (item.what.isNotEmpty)
                        Padding(padding: const EdgeInsets.only(top: 4), child: Text(item.what)),
                      if (item.why.isNotEmpty)
                        Padding(
                          padding: const EdgeInsets.only(top: 4),
                          child: Text(item.why, style: const TextStyle(color: Colors.white70)),
                        ),
                    ]),
                  ),
                ),
            ]),
          ),
        );
      },
    );
  }
}
