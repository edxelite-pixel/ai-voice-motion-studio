import 'package:flutter_test/flutter_test.dart';
import 'package:ai_voice_motion_studio/app/voice_motion_app.dart';
import 'package:flutter/material.dart';

void main() {
  testWidgets('home screen shows the TTS foundation', (tester) async {
    await tester.pumpWidget(const VoiceMotionApp());
    expect(find.text('Text to Speech'), findsOneWidget);
    expect(find.text('Awaaz banao'), findsOneWidget);
    expect(find.text('हिन्दी'), findsOneWidget);
  });
}
