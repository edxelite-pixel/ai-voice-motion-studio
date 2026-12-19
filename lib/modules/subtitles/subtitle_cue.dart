/// One timed subtitle line. Invalid cues are rejected at creation time.
class SubtitleCue {
  SubtitleCue({
    required this.start,
    required this.end,
    required this.text,
  }) {
    if (start.isNegative) {
      throw ArgumentError.value(start, 'start', 'Must not be negative.');
    }
    if (end <= start) {
      throw ArgumentError.value(end, 'end', 'Must be later than start.');
    }
    if (text.trim().isEmpty) {
      throw ArgumentError.value(text, 'text', 'Must not be empty.');
    }
  }

  final Duration start;
  final Duration end;
  final String text;
}
