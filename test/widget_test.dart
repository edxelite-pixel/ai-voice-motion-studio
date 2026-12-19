import 'package:flutter_test/flutter_test.dart';
import 'package:ai_voice_motion_studio/app/voice_motion_app.dart';

void main() {
  testWidgets('home screen shows the TTS foundation', (tester) async {
    await tester.pumpWidget(const VoiceMotionApp());
    expect(find.text('Text to Speech'), findsOneWidget);
    expect(find.text('हिन्दी'), findsOneWidget);

    await tester.scrollUntilVisible(find.text('Awaaz banao'), 300);
    expect(find.text('Awaaz banao'), findsOneWidget);
  });
}
