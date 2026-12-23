import 'package:flutter/material.dart';

import 'app_state.dart';
import 'native.dart';
import 'screens/briefing_screen.dart';
import 'screens/feed_screen.dart';
import 'screens/history_screen.dart';
import 'screens/saved_screen.dart';
import 'screens/settings_screen.dart';
import 'ui/item_tile.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  runApp(TechGlanceApp(state: AppState()));
}

class TechGlanceApp extends StatelessWidget {
  const TechGlanceApp({super.key, required this.state});

  final AppState state;

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'TechGlance',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        useMaterial3: true,
        brightness: Brightness.dark,
        colorScheme: ColorScheme.fromSeed(seedColor: accent, brightness: Brightness.dark, surface: Colors.black),
        scaffoldBackgroundColor: Colors.black,
      ),
      home: Home(state: state),
    );
  }
}

class Home extends StatefulWidget {
  const Home({super.key, required this.state});

  final AppState state;

  @override
  State<Home> createState() => _HomeState();
}

class _HomeState extends State<Home> with WidgetsBindingObserver {
  int tab = 0;
  final visited = <int>{0};

  AppState get state => widget.state;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _start();
  }

  Future<void> _start() async {
    try {
      await state.init(onOpenTab: _openTab);
      _openTab(await Native.launchTab());
      if (state.configured && state.isStale()) await state.refresh();
    } catch (e) {
      debugPrint('start: $e');
    }
  }

  void _openTab(int index) {
    if (!mounted || index < 0 || index > 3) return;
    setState(() {
      tab = index;
      visited.add(index);
    });
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState lifecycle) {
    if (lifecycle == AppLifecycleState.resumed) {
      state.load().then((_) {
        if (state.configured && state.isStale()) state.refresh();
      });
    }
  }

  void _openSettings() {
    Navigator.push(context, MaterialPageRoute(builder: (_) => SettingsScreen(state: state)))
        .then((_) => state.load());
  }

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: state,
      builder: (context, _) {
        final pages = [
          FeedScreen(state: state, openSettings: _openSettings),
          BriefingScreen(state: state),
          SavedScreen(state: state),
          // Geçmiş, arşivi okuduğu için ilk kez açılana kadar kurulmaz.
          if (visited.contains(3)) HistoryScreen(state: state) else const SizedBox.shrink(),
        ];
        return Scaffold(
          appBar: AppBar(
            title: const Text('TechGlance', style: TextStyle(fontWeight: FontWeight.bold)),
            backgroundColor: Colors.black,
            actions: [
              IconButton(icon: const Icon(Icons.settings_outlined), onPressed: _openSettings),
            ],
          ),
          body: SafeArea(child: IndexedStack(index: tab, children: pages)),
          bottomNavigationBar: NavigationBar(
            backgroundColor: const Color(0xFF0A0A0A),
            selectedIndex: tab,
            onDestinationSelected: _openTab,
            destinations: const [
              NavigationDestination(icon: Icon(Icons.dynamic_feed_outlined), label: 'Akış'),
              NavigationDestination(icon: Icon(Icons.wb_twilight_outlined), label: 'Brifing'),
              NavigationDestination(icon: Icon(Icons.bookmark_border), label: 'Kayıtlı'),
              NavigationDestination(icon: Icon(Icons.history), label: 'Geçmiş'),
            ],
          ),
        );
      },
    );
  }
}
