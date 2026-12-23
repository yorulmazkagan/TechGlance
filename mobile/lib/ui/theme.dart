import 'package:flutter/material.dart';

/// Renkler uygulama simgesindeki neon tabeladan alındı.
const neon = Color(0xFFB14CFF);
const neonCore = Color(0xFFF0D6FF);
const plum = Color(0xFF150A26);
const plumLine = Color(0xFF33205A);
const ink = Color(0xFFF4EEFB);
const muted = Color(0xFFA99BC2);
const accent = neon;

const displayFont = 'SpaceGrotesk';

ThemeData buildTheme() {
  const scheme = ColorScheme.dark(
    primary: neon,
    onPrimary: Colors.white,
    primaryContainer: Color(0xFF3B1769),
    onPrimaryContainer: neonCore,
    secondary: neonCore,
    onSecondary: Colors.black,
    secondaryContainer: Color(0xFF2A1450),
    onSecondaryContainer: neonCore,
    surface: Colors.black,
    onSurface: ink,
    onSurfaceVariant: muted,
    surfaceContainerHighest: plum,
    outline: plumLine,
    outlineVariant: plumLine,
    error: Color(0xFFFF7A9C),
  );
  final base = ThemeData(useMaterial3: true, colorScheme: scheme, scaffoldBackgroundColor: Colors.black);
  TextStyle display(TextStyle? s, FontWeight w) => (s ?? const TextStyle()).copyWith(
      fontFamily: displayFont, fontWeight: w, color: ink, letterSpacing: -0.2);
  final text = base.textTheme.copyWith(
    headlineSmall: display(base.textTheme.headlineSmall, FontWeight.w700),
    titleLarge: display(base.textTheme.titleLarge, FontWeight.w700),
    titleMedium: display(base.textTheme.titleMedium, FontWeight.w700),
    titleSmall: display(base.textTheme.titleSmall, FontWeight.w700),
    bodyLarge: base.textTheme.bodyLarge?.copyWith(color: ink, height: 1.35),
    bodyMedium: base.textTheme.bodyMedium?.copyWith(color: ink, height: 1.4),
    bodySmall: base.textTheme.bodySmall?.copyWith(color: muted),
    labelMedium: base.textTheme.labelMedium?.copyWith(color: muted),
  );
  final rounded = RoundedRectangleBorder(borderRadius: BorderRadius.circular(14));
  return base.copyWith(
    textTheme: text,
    dividerTheme: const DividerThemeData(color: plumLine, thickness: 1),
    appBarTheme: AppBarTheme(
      backgroundColor: Colors.black,
      surfaceTintColor: Colors.transparent,
      titleTextStyle: text.titleLarge,
      iconTheme: const IconThemeData(color: ink),
    ),
    navigationBarTheme: NavigationBarThemeData(
      backgroundColor: Colors.black,
      surfaceTintColor: Colors.transparent,
      indicatorColor: const Color(0xFF2A1450),
      iconTheme: WidgetStateProperty.resolveWith(
          (s) => IconThemeData(color: s.contains(WidgetState.selected) ? neonCore : muted)),
      labelTextStyle: WidgetStateProperty.resolveWith((s) =>
          TextStyle(fontSize: 12, color: s.contains(WidgetState.selected) ? neonCore : muted)),
    ),
    chipTheme: base.chipTheme.copyWith(
      backgroundColor: Colors.black,
      selectedColor: const Color(0xFF3B1769),
      showCheckmark: false,
      side: const BorderSide(color: plumLine),
      labelStyle: const TextStyle(color: ink, fontSize: 13),
      shape: const StadiumBorder(),
    ),
    bottomSheetTheme: const BottomSheetThemeData(
      backgroundColor: plum,
      surfaceTintColor: Colors.transparent,
      dragHandleColor: neon,
    ),
    dialogTheme: const DialogThemeData(backgroundColor: plum, surfaceTintColor: Colors.transparent),
    snackBarTheme: SnackBarThemeData(
      backgroundColor: const Color(0xFF2A1450),
      contentTextStyle: const TextStyle(color: ink),
      behavior: SnackBarBehavior.floating,
      shape: rounded,
    ),
    filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(
          backgroundColor: const Color(0xFF8A2BE2), foregroundColor: Colors.white, shape: rounded),
    ),
    outlinedButtonTheme: OutlinedButtonThemeData(
      style: OutlinedButton.styleFrom(
          foregroundColor: neonCore, side: const BorderSide(color: plumLine), shape: rounded),
    ),
    floatingActionButtonTheme:
        const FloatingActionButtonThemeData(backgroundColor: Color(0xFF8A2BE2), foregroundColor: Colors.white),
    inputDecorationTheme: InputDecorationTheme(
      enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(14), borderSide: const BorderSide(color: plumLine)),
      focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(14), borderSide: const BorderSide(color: neon, width: 1.5)),
      labelStyle: const TextStyle(color: muted),
      hintStyle: const TextStyle(color: muted),
    ),
    progressIndicatorTheme: const ProgressIndicatorThemeData(color: neon),
  );
}

/// Haberin önemini gösteren neon tüp: önem arttıkça parlar, sıradan haberde sönük kalır.
class NeonTube extends StatelessWidget {
  const NeonTube({super.key, required this.importance});

  final int importance;

  @override
  Widget build(BuildContext context) {
    final lit = importance >= 80;
    final warm = importance >= 60;
    return Container(
      width: 3,
      decoration: BoxDecoration(
        color: lit ? neonCore : (warm ? neon : plumLine),
        borderRadius: BorderRadius.circular(3),
        boxShadow: lit
            ? const [BoxShadow(color: neon, blurRadius: 10, spreadRadius: 1.5)]
            : warm
                ? [BoxShadow(color: neon.withValues(alpha: 0.45), blurRadius: 6)]
                : null,
      ),
    );
  }
}

/// Tabela gibi yanan çerçeve. Ekranda en çok bir öğede kullanılır.
BoxDecoration neonFrame() => BoxDecoration(
      color: plum,
      borderRadius: BorderRadius.circular(22),
      border: Border.all(color: neon, width: 1.6),
      boxShadow: [BoxShadow(color: neon.withValues(alpha: 0.42), blurRadius: 22)],
    );

class Wordmark extends StatelessWidget {
  const Wordmark({super.key});

  @override
  Widget build(BuildContext context) => const Text(
        'TechGlance',
        style: TextStyle(
          fontFamily: displayFont,
          fontWeight: FontWeight.w700,
          fontSize: 24,
          letterSpacing: -0.6,
          color: neonCore,
          shadows: [Shadow(color: neon, blurRadius: 14), Shadow(color: neon, blurRadius: 4)],
        ),
      );
}
