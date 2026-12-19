/// Boundary for an offline speech engine. A real engine is added only after
/// model, voice, dataset and runtime licenses are audited.
abstract interface class TtsEngine {
  Future<void> initialize();
  Future<TtsAudio> synthesize({required String text, required String language});
  Future<void> dispose();
}

class TtsAudio {
  const TtsAudio({required this.bytes, required this.sampleRate});
  final List<int> bytes;
  final int sampleRate;
}
