const categoryLabels = {
  'ai': 'Yapay zekâ',
  'quantum': 'Kuantum',
  'systems': 'Sistemler',
  'security': 'Güvenlik',
  'hardware': 'Donanım',
  'science': 'Bilim',
  'dev': 'Yazılım',
  'other': 'Diğer',
};

String categoryLabel(String c) => categoryLabels[c] ?? c;

String two(int n) => n.toString().padLeft(2, '0');

String clock(DateTime t) => '${two(t.hour)}:${two(t.minute)}';

String relativeTime(DateTime? t, {DateTime? now}) {
  if (t == null) return '';
  final n = now ?? DateTime.now();
  final d = n.difference(t);
  if (d.inMinutes < 1) return 'az önce';
  if (d.inMinutes < 60) return '${d.inMinutes} dk';
  if (d.inHours < 24) return '${d.inHours} sa';
  if (d.inDays == 1) return 'dün';
  if (d.inDays < 7) return '${d.inDays} gün';
  return '${two(t.day)}.${two(t.month)}';
}

String ago(DateTime? t) {
  final r = relativeTime(t);
  if (r.endsWith(' dk') || r.endsWith(' sa') || r.endsWith(' gün')) return '$r önce';
  return r;
}

String dayHeader(DateTime t, {DateTime? now}) {
  final n = now ?? DateTime.now();
  final today = DateTime(n.year, n.month, n.day);
  final day = DateTime(t.year, t.month, t.day);
  final diff = today.difference(day).inDays;
  if (diff == 0) return 'Bugün';
  if (diff == 1) return 'Dün';
  return '${two(t.day)}.${two(t.month)}.${t.year}';
}

String syncMessage(String result) {
  switch (result) {
    case 'updated':
      return 'Yeni haberler alındı';
    case 'not_modified':
      return 'Yeni bir şey yok';
    case 'not_configured':
      return 'Önce ayarları doldur';
    case 'busy':
      return 'Zaten yenileniyor';
    case 'http_401':
      return 'Token geçersiz';
    case 'http_404':
      return 'Repo ya da data dalı bulunamadı';
    case 'bad_json':
      return 'Sunucu dosyası okunamadı';
    default:
      return 'Bağlantı hatası ($result)';
  }
}
