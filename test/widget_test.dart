import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:ai_voice_motion_studio/app/voice_motion_app.dart';

void main() {
  testWidgets('home screen shows the TTS foundation', (tester) async {
    await tester.pumpWidget(const VoiceMotionApp());
    expect(find.text('Text to Speech'), findsOneWidget);
    expect(find.text('हिन्दी'), findsOneWidget);
    expect(find.text('English'), findsOneWidget);
    expect(find.text('Awaaz banao'), findsOneWidget);
  });

  testWidgets('text editor updates word and character counts', (tester) async {
    tester.view.physicalSize = const Size(1080, 2400);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    await tester.pumpWidget(const VoiceMotionApp());
    await tester.enterText(find.byType(TextField), 'Namaste duniya');
    await tester.pump();

    expect(find.text('2 words'), findsOneWidget);
    expect(find.text('Characters: 14'), findsOneWidget);
    expect(find.text('Estimated audio: ~1s'), findsOneWidget);
  });
}
