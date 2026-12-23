import 'dart:math';

import 'package:flutter/material.dart';

import '../app_state.dart';
import '../native.dart';
import '../ui/links.dart';
import 'status_screen.dart';
import '../ui/theme.dart';

class SettingsScreen extends StatefulWidget {
  const SettingsScreen({super.key, required this.state});

  final AppState state;

  @override
  State<SettingsScreen> createState() => _SettingsScreenState();
}

class _SettingsScreenState extends State<SettingsScreen> {
  final owner = TextEditingController();
  final repo = TextEditingController();
  final token = TextEditingController();
  final topic = TextEditingController();
  final appRepo = TextEditingController();
  bool breaking = true;
  bool showToken = false;
  bool busy = false;

  @override
  void initState() {
    super.initState();
    final c = widget.state.config;
    owner.text = '${c['owner'] ?? ''}';
    repo.text = '${c['repo'] ?? 'techglance-feed'}';
    token.text = '${c['token'] ?? ''}';
    topic.text = '${c['topic'] ?? ''}';
    appRepo.text = '${c['appRepo'] ?? ''}'.isEmpty ? 'yorulmazkagan/TechGlance' : '${c['appRepo']}';
    breaking = c['breakingEnabled'] != false;
  }

  @override
  void dispose() {
    for (final c in [owner, repo, token, topic, appRepo]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _save({bool test = false}) async {
    setState(() => busy = true);
    try {
      await widget.state.saveConfig({
        'owner': owner.text,
        'repo': repo.text,
        'token': token.text,
        'topic': topic.text,
        'appRepo': appRepo.text,
        'breakingEnabled': breaking,
      });
      if (!mounted) return;
      if (test) {
        final r = await Native.testConnection();
        if (!mounted) return;
        toast(context, r == 'ok' ? 'Bağlantı çalışıyor' : r);
        if (r == 'ok') await widget.state.refresh();
      } else {
        toast(context, 'Kaydedildi');
      }
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  Future<void> _checkUpdate() async {
    final rel = await Native.latestRelease();
    final status = await Native.status();
    if (!mounted) return;
    if (rel == null) {
      toast(context, 'Sürüm bilgisi alınamadı (uygulama reposu doğru mu?)');
      return;
    }
    final current = '${status['appVersion']}';
    final tag = '${rel['tag']}'.replaceFirst('v', '');
    if (tag == current) {
      toast(context, 'Güncel ($current)');
    } else {
      final url = '${rel['apk']}'.isNotEmpty ? '${rel['apk']}' : '${rel['page']}';
      await openLink(context, url);
    }
  }

  String _randomTopic() {
    const chars = 'abcdefghijkmnpqrstuvwxyz23456789';
    final r = Random.secure();
    return 'tg-${List.generate(16, (_) => chars[r.nextInt(chars.length)]).join()}';
  }

  Widget _field(TextEditingController c, String label, {String? hint, bool secret = false, Widget? suffix}) =>
      Padding(
        padding: const EdgeInsets.only(bottom: 12),
        child: TextField(
          controller: c,
          obscureText: secret && !showToken,
          autocorrect: false,
          enableSuggestions: false,
          decoration: InputDecoration(labelText: label, hintText: hint, suffixIcon: suffix,
              border: const OutlineInputBorder()),
        ),
      );

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Scaffold(
      appBar: AppBar(title: const Text('Ayarlar'), actions: [
        IconButton(
          tooltip: 'Sistem durumu',
          icon: const Icon(Icons.monitor_heart_outlined),
          onPressed: () => Navigator.push(
              context, MaterialPageRoute(builder: (_) => StatusScreen(state: widget.state))),
        ),
      ]),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Text('Sunucu', style: theme.textTheme.titleMedium),
          const SizedBox(height: 12),
          _field(owner, 'GitHub kullanıcı adı'),
          _field(repo, 'Sunucu reposu', hint: 'techglance-feed'),
          _field(token, 'Token', hint: 'github_pat_...', secret: true,
              suffix: IconButton(
                icon: Icon(showToken ? Icons.visibility_off : Icons.visibility),
                onPressed: () => setState(() => showToken = !showToken),
              )),
          _field(topic, 'Bildirim konusu (FCM_TOPIC)',
              suffix: IconButton(
                tooltip: 'Rastgele üret',
                icon: const Icon(Icons.casino_outlined),
                onPressed: () => setState(() => topic.text = _randomTopic()),
              )),
          Text('Konu, sunucudaki FCM_TOPIC secret\'ı ile aynı olmalı.',
              style: theme.textTheme.bodySmall?.copyWith(color: muted)),
          const SizedBox(height: 8),
          Row(children: [
            Expanded(
              child: FilledButton(
                onPressed: busy ? null : () => _save(test: true),
                child: const Text('Kaydet ve test et'),
              ),
            ),
          ]),
          const Divider(height: 32),
          Text('Bildirimler', style: theme.textTheme.titleMedium),
          SwitchListTile(
            contentPadding: EdgeInsets.zero,
            title: const Text('Çok önemli gelişmeler'),
            subtitle: const Text('Çoğu gün hiç gelmez. Günde en çok 1, olağanüstü bir olayda 2.'),
            value: breaking,
            onChanged: (v) {
              setState(() => breaking = v);
              _save();
            },
          ),
          const Divider(height: 32),
          Text('MIUI ayarları', style: theme.textTheme.titleMedium),
          const SizedBox(height: 4),
          Text(
            'Bildirimlerin kapalı uygulamaya da ulaşması için üçü de gerekli: '
            'otomatik başlatma açık, pil tasarrufu "Kısıtlama yok", bildirim izni açık.',
            style: theme.textTheme.bodySmall?.copyWith(color: muted),
          ),
          const SizedBox(height: 8),
          Wrap(spacing: 8, runSpacing: 8, children: [
            OutlinedButton(onPressed: Native.openAutostart, child: const Text('Otomatik başlatma')),
            OutlinedButton(onPressed: Native.openAppSettings, child: const Text('Pil tasarrufu')),
            OutlinedButton(onPressed: Native.openNotificationSettings, child: const Text('Bildirim izni')),
          ]),
          const Divider(height: 32),
          Text('Beğeniler', style: theme.textTheme.titleMedium),
          const SizedBox(height: 4),
          ListenableBuilder(
            listenable: widget.state,
            builder: (context, _) {
              final values = widget.state.votes.values;
              return Row(children: [
                Expanded(
                  child: Text(
                    '${values.where((v) => v > 0).length} beğeni, ${values.where((v) => v < 0).length} beğenmeme. '
                    'Sıralama bunlara göre değişir.',
                    style: theme.textTheme.bodySmall?.copyWith(color: muted),
                  ),
                ),
                TextButton(
                  onPressed: values.isEmpty ? null : widget.state.resetVotes,
                  child: const Text('Sıfırla'),
                ),
              ]);
            },
          ),
          const Divider(height: 32),
          Text('Güncelleme', style: theme.textTheme.titleMedium),
          const SizedBox(height: 12),
          _field(appRepo, 'Uygulama reposu (isteğe bağlı)', hint: 'kullanici/TechGlance'),
          OutlinedButton(
            onPressed: () async {
              await _save();
              await _checkUpdate();
            },
            child: const Text('Yeni sürüm var mı?'),
          ),
        ],
      ),
    );
  }
}
