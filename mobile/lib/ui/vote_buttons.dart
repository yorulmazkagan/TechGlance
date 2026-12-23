import 'package:flutter/material.dart';

import '../app_state.dart';
import '../models.dart';
import 'theme.dart';

class VoteButtons extends StatelessWidget {
  const VoteButtons({super.key, required this.item, required this.state, this.size = 18});

  final NewsItem item;
  final AppState state;
  final double size;

  Widget _button(int value, IconData on, IconData off, Color color, String label) {
    final active = state.voteOf(item.id) == value;
    return IconButton(
      tooltip: label,
      iconSize: size,
      visualDensity: VisualDensity.compact,
      onPressed: () => state.vote(item, value),
      icon: Icon(active ? on : off, color: active ? color : const Color(0xFF6F5E8C)),
    );
  }

  @override
  Widget build(BuildContext context) => Row(mainAxisSize: MainAxisSize.min, children: [
        _button(1, Icons.thumb_up, Icons.thumb_up_outlined, neonCore, 'Beğendim, benzerleri üste çıksın'),
        _button(-1, Icons.thumb_down, Icons.thumb_down_outlined, const Color(0xFFFF7A9C), 'İlgimi çekmiyor'),
      ]);
}
