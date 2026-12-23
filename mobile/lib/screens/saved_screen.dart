import 'package:flutter/material.dart';

import '../app_state.dart';
import '../models.dart';
import '../native.dart';
import '../ui/format.dart';
import '../ui/item_tile.dart';
import '../ui/links.dart';
import '../ui/theme.dart';

class SavedScreen extends StatelessWidget {
  const SavedScreen({super.key, required this.state});

  final AppState state;

  Future<void> _askUrl(BuildContext context) async {
    final controller = TextEditingController();
    final url = await showDialog<String>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Bağlantıyı özetle'),
        content: TextField(
          controller: controller,
          autofocus: true,
          keyboardType: TextInputType.url,
          decoration: const InputDecoration(hintText: 'https://...'),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('Vazgeç')),
          FilledButton(onPressed: () => Navigator.pop(context, controller.text.trim()), child: const Text('Özetle')),
        ],
      ),
    );
    controller.dispose();
    if (url == null || url.isEmpty) return;
    if (!url.startsWith('http')) {
      if (context.mounted) toast(context, 'Bağlantı http ile başlamalı');
      return;
    }
    await Native.request('url', url: url);
    if (context.mounted) toast(context, 'İstendi, yaklaşık 1 dk içinde bildirim gelir');
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final results = state.results.take(20).toList();
    return Scaffold(
      backgroundColor: Colors.transparent,
      floatingActionButton: FloatingActionButton.extended(
        onPressed: () => _askUrl(context),
        icon: const Icon(Icons.link),
        label: const Text('Link özetle'),
      ),
      body: ListView(
        padding: const EdgeInsets.only(bottom: 96),
        children: [
          if (results.isNotEmpty) ...[
            _Section('İstenen özetler'),
            for (final r in results) _ResultTile(result: r),
          ],
          _Section('Sonra oku (${state.bookmarks.length})'),
          if (state.bookmarks.isEmpty)
            Padding(
              padding: const EdgeInsets.all(16),
              child: Text('Bir habere uzun basarak ya da bildirimdeki "Sonra oku" ile kaydedebilirsin.',
                  style: theme.textTheme.bodyMedium?.copyWith(color: muted)),
            ),
          for (final item in state.bookmarks) ItemTile(item: item, state: state),
        ],
      ),
    );
  }
}

class _Section extends StatelessWidget {
  const _Section(this.text);

  final String text;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.fromLTRB(16, 16, 16, 4),
        child: Text(text, style: Theme.of(context).textTheme.titleSmall?.copyWith(color: accent)),
      );
}

class _ResultTile extends StatelessWidget {
  const _ResultTile({required this.result});

  final OnDemandResult result;

  @override
  Widget build(BuildContext context) {
    return ExpansionTile(
      title: Text(result.ok ? result.title : 'Alınamadı: ${result.url}', maxLines: 2, overflow: TextOverflow.ellipsis),
      subtitle: Text(ago(result.receivedAt), style: const TextStyle(color: muted)),
      childrenPadding: const EdgeInsets.fromLTRB(16, 0, 16, 12),
      expandedCrossAxisAlignment: CrossAxisAlignment.start,
      children: [
        if (result.ok) Text(result.summary) else Text(result.error),
        for (final d in result.details)
          Padding(padding: const EdgeInsets.only(top: 6), child: Text('•  $d')),
        Align(
          alignment: Alignment.centerRight,
          child: TextButton(onPressed: () => openLink(context, result.url), child: const Text('Kaynağı aç')),
        ),
      ],
    );
  }
}
