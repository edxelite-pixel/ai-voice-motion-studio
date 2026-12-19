import 'package:flutter_test/flutter_test.dart';
import 'package:ai_voice_motion_studio/modules/subtitles/subtitle_cue.dart';
import 'package:ai_voice_motion_studio/modules/subtitles/subtitle_format.dart';

void main() {
  test('formats SRT timestamps and cue numbering', () {
    final result = formatSubtitles([
      const SubtitleCue(start: Duration(milliseconds: 1250), end: Duration(seconds: 3), text: 'नमस्ते'),
    ], SubtitleFormat.srt);
    expect(result, contains('1\n00:00:01,250 --> 00:00:03,000\nनमस्ते'));
  });

  test('formats WebVTT header and timestamps', () {
    final result = formatSubtitles([
      const SubtitleCue(start: Duration.zero, end: Duration(seconds: 2), text: 'Hello'),
    ], SubtitleFormat.vtt);
    expect(result, startsWith('WEBVTT'));
    expect(result, contains('00:00:00.000 --> 00:00:02.000'));
  });
}
