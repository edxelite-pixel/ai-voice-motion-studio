import 'subtitle_cue.dart';

enum SubtitleFormat { srt, vtt }

String formatSubtitles(List<SubtitleCue> cues, SubtitleFormat format) {
  final out = StringBuffer();
  if (format == SubtitleFormat.vtt) out.writeln('WEBVTT\n');
  for (var i = 0; i < cues.length; i++) {
    final cue = cues[i];
    if (format == SubtitleFormat.srt) out.writeln(i + 1);
    out.writeln('${_stamp(cue.start, format)} --> ${_stamp(cue.end, format)}');
    out.writeln(cue.text);
    out.writeln();
  }
  return out.toString();
}

String _stamp(Duration value, SubtitleFormat format) {
  final totalMs = value.inMilliseconds < 0 ? 0 : value.inMilliseconds;
  final hours = totalMs ~/ 3600000;
  final minutes = (totalMs ~/ 60000) % 60;
  final seconds = (totalMs ~/ 1000) % 60;
  final millis = totalMs % 1000;
  final separator = format == SubtitleFormat.srt ? ',' : '.';
  return '${hours.toString().padLeft(2, '0')}:${minutes.toString().padLeft(2, '0')}:${seconds.toString().padLeft(2, '0')}$separator${millis.toString().padLeft(3, '0')}';
}
