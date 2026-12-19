import 'package:flutter/material.dart';
import '../modules/tts/ui/home_page.dart';

class VoiceMotionApp extends StatelessWidget {
  const VoiceMotionApp({super.key});

  @override
  Widget build(BuildContext context) {
    const seed = Color(0xFF8B7CFF);
    return MaterialApp(
      title: 'AI Voice & Motion Studio',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        colorScheme: ColorScheme.fromSeed(seedColor: seed, brightness: Brightness.dark),
        useMaterial3: true,
        scaffoldBackgroundColor: const Color(0xFF101018),
        cardTheme: CardThemeData(color: const Color(0xFF1B1B27), elevation: 0),
      ),
      home: const HomePage(),
    );
  }
}
