import 'package:flutter/material.dart';

import '../app_state.dart';
import '../models.dart';
import '../native.dart';
import '../ui/format.dart';

class StatusScreen extends StatefulWidget {
  const StatusScreen({super.key, required this.state});

  final AppState state;

  @override
  State<StatusScreen> createState() => _StatusScreenState();
}

class _StatusScreenState extends State<StatusScreen> {
  Map<String, dynamic> status = {};

  @override
  void initState() {
    super.initState();
    Native.status().then((s) {
      if (mounted) setState(() => status = s);
    });
  }

  DateTime? _ms(Object? v) => v is num && v > 0 ? DateTime.fromMillisecondsSinceEpoch(v.toInt()) : null;

  Widget _row(String label, String value, {bool ok = true}) => ListTile(
        dense: true,
        title: Text(label),
        trailing: Text(value, style: TextStyle(color: ok ? Colors.white70 : Colors.orangeAccent)),
      );

  @override
  Widget build(BuildContext context) {
    final feed = widget.state.feed;
    final quota = feed?.quota ?? const {};
    final theme = Theme.of(context);
    return Scaffold(
      appBar: AppBar(title: const Text('Sistem durumu')),
      body: ListView(children: [
        _row('Bildirim altyapısı', status['fcmAvailable'] == true ? 'hazır' : 'Firebase yok',
            ok: status['fcmAvailable'] == true),
        _row('Abone olunan konu', '${status['subscribedTopic'] ?? ''}'.isEmpty ? 'yok' : 'var',
            ok: '${status['subscribedTopic'] ?? ''}'.isNotEmpty),
        _row('Bildirim izni', status['notificationsAllowed'] == true ? 'açık' : 'kapalı',
            ok: status['notificationsAllowed'] == true),
        _row('Pil kısıtlaması', status['batteryUnrestricted'] == true ? 'yok' : 'var',
            ok: status['batteryUnrestricted'] == true),
        _row('Son eşitleme', '${ago(_ms(status['lastSyncAt']))} ${status['lastSyncResult'] ?? ''}'.trim()),
        _row('Son yeni veri', ago(_ms(status['lastUpdateAt']))),
        _row('Son push', '${ago(_ms(status['lastPushAt']))} ${status['lastPushType'] ?? ''}'.trim()),
        _row('Bekleyen istek', '${status['pendingRequests'] ?? 0}'),
        _row('Uygulama sürümü', '${status['appVersion'] ?? ''}'),
        const Divider(),
        _row('Sunucu durumu', feed?.status ?? '-', ok: feed?.status == 'ok'),
        _row('Sunucu güncellemesi', ago(feed?.generatedAt)),
        _row('Model', feed?.model ?? '-'),
        _row('Bugünkü kota', 'özet ${quota['regular'] ?? 0}/12 · brifing ${quota['briefing'] ?? 0}/2 · istek ${quota['ondemand'] ?? 0}/10'),
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 16, 16, 4),
          child: Text('Kaynaklar', style: theme.textTheme.titleSmall),
        ),
        for (final SourceHealth s in feed?.sources ?? const <SourceHealth>[])
          _row(s.name, s.ok ? 'çalışıyor' : '${s.failCount} kez hata', ok: s.ok),
      ]),
    );
  }
}
