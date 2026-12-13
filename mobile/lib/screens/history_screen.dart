import 'package:flutter/material.dart';

import '../app_state.dart';
import '../models.dart';
import '../ui/format.dart';
import '../ui/item_tile.dart';

String fold(String s) => s
    .replaceAll('İ', 'i')
    .replaceAll('I', 'ı')
    .toLowerCase()
    .replaceAll('ı', 'i')
    .replaceAll('ş', 's')
    .replaceAll('ğ', 'g')
    .replaceAll('ü', 'u')
    .replaceAll('ö', 'o')
    .replaceAll('ç', 'c');

class HistoryScreen extends StatefulWidget {
  const HistoryScreen({super.key, required this.state});

  final AppState state;

  @override
  State<HistoryScreen> createState() => _HistoryScreenState();
}

class _HistoryScreenState extends State<HistoryScreen> {
  String query = '';

  @override
  void initState() {
    super.initState();
    widget.state.loadArchive();
  }

  @override
  Widget build(BuildContext context) {
    final all = widget.state.archive;
    if (all == null) return const Center(child: CircularProgressIndicator());
    final terms = fold(query).split(' ').where((t) => t.isNotEmpty).toList();
    final matches = terms.isEmpty
        ? all
        : all.where((i) {
            final hay = fold('${i.title} ${i.summary} ${i.source} ${i.details.join(' ')}');
            return terms.every(hay.contains);
          }).toList();
    final shown = matches.take(300).toList();
    final rows = <Widget>[];
    String? lastDay;
    for (final NewsItem item in shown) {
      final day = item.publishedAt == null ? 'Tarihsiz' : dayHeader(item.publishedAt!);
      if (day != lastDay) {
        rows.add(Padding(
          padding: const EdgeInsets.fromLTRB(16, 16, 16, 4),
          child: Text(day, style: Theme.of(context).textTheme.titleSmall?.copyWith(color: accent)),
        ));
        lastDay = day;
      }
      rows.add(ItemTile(item: item, state: widget.state));
    }
    return Column(children: [
      Padding(
        padding: const EdgeInsets.fromLTRB(12, 8, 12, 4),
        child: TextField(
          onChanged: (v) => setState(() => query = v),
          decoration: InputDecoration(
            prefixIcon: const Icon(Icons.search),
            hintText: 'Son 30 günde ara (${all.length} haber)',
            filled: true,
            fillColor: const Color(0xFF151515),
            border: OutlineInputBorder(borderRadius: BorderRadius.circular(12), borderSide: BorderSide.none),
          ),
        ),
      ),
      if (terms.isNotEmpty)
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 16),
          child: Align(
            alignment: Alignment.centerLeft,
            child: Text('${matches.length} sonuç', style: const TextStyle(color: Colors.white54)),
          ),
        ),
      Expanded(child: ListView(children: rows)),
    ]);
  }
}
