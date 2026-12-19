import 'package:flutter/material.dart';

class HomePage extends StatefulWidget {
  const HomePage({super.key});

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  static const double _wordsPerMinute = 150;

  final _textController = TextEditingController();
  String _language = 'Hindi';
  bool _showAdvanced = false;
  double _speed = 1;
  int _commaPauseMs = 220;
  int _sentencePauseMs = 300;
  int _paragraphPauseMs = 600;

  int get _wordCount {
    final text = _textController.text.trim();
    return text.isEmpty ? 0 : text.split(RegExp(r'\s+')).length;
  }

  int get _characterCount => _textController.text.runes.length;

  Duration get _estimatedDuration {
    if (_wordCount == 0) return Duration.zero;
    final seconds = (_wordCount / _wordsPerMinute / _speed * 60).round();
    return Duration(seconds: seconds);
  }

  String get _estimatedDurationLabel {
    final duration = _estimatedDuration;
    final minutes = duration.inMinutes;
    final seconds = duration.inSeconds % 60;
    if (minutes == 0) return '~${seconds}s';
    return seconds == 0 ? '~${minutes}m' : '~${minutes}m ${seconds}s';
  }

  @override
  void dispose() {
    _textController.dispose();
    super.dispose();
  }

  Widget _pauseSlider({
    required String title,
    required int value,
    required ValueChanged<int> onChanged,
  }) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          children: [
            Expanded(child: Text(title)),
            Text('$value ms', style: Theme.of(context).textTheme.labelLarge),
          ],
        ),
        Slider(
          value: value.toDouble(),
          min: 0,
          max: 3000,
          divisions: 30,
          label: '$value ms',
          onChanged: (next) => onChanged(next.round()),
        ),
      ],
    );
  }

  @override
  Widget build(BuildContext context) {
    final colors = Theme.of(context).colorScheme;
    final duration = _estimatedDurationLabel;

    return Scaffold(
      appBar: AppBar(
        title: const Text(
          'Voice & Motion Studio',
          style: TextStyle(fontWeight: FontWeight.w700),
        ),
        actions: [
          IconButton(
            onPressed: null,
            icon: const Icon(Icons.history_rounded),
            tooltip: 'History will be available with audio generation',
          ),
        ],
      ),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.fromLTRB(18, 12, 18, 28),
          children: [
            Text(
              'Text to Speech',
              style: Theme.of(context)
                  .textTheme
                  .headlineMedium
                  ?.copyWith(fontWeight: FontWeight.bold),
            ),
            const SizedBox(height: 6),
            Text(
              'Hindi aur English text ko offline awaaz mein badalne ke liye studio.',
              style: TextStyle(color: colors.onSurfaceVariant),
            ),
            const SizedBox(height: 22),
            Card(
              child: Padding(
                padding: const EdgeInsets.all(16),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text('Language',
                        style: Theme.of(context).textTheme.titleMedium),
                    const SizedBox(height: 10),
                    SegmentedButton<String>(
                      segments: const [
                        ButtonSegment(
                          value: 'Hindi',
                          label: Text('हिन्दी'),
                          icon: Icon(Icons.translate),
                        ),
                        ButtonSegment(
                          value: 'English',
                          label: Text('English'),
                          icon: Icon(Icons.language),
                        ),
                      ],
                      selected: {_language},
                      onSelectionChanged: (value) =>
                          setState(() => _language = value.first),
                    ),
                    const SizedBox(height: 14),
                    ListTile(
                      contentPadding: EdgeInsets.zero,
                      leading: const Icon(Icons.record_voice_over_outlined),
                      title: const Text('Voice'),
                      subtitle: const Text(
                        'Voice options will unlock after model licensing and Android checks.',
                      ),
                      trailing: const Icon(Icons.lock_outline),
                    ),
                  ],
                ),
              ),
            ),
            const SizedBox(height: 14),
            Card(
              child: Padding(
                padding: const EdgeInsets.all(16),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        Text('Your text',
                            style: Theme.of(context).textTheme.titleMedium),
                        const Spacer(),
                        Text('$_wordCount words',
                            style: TextStyle(color: colors.onSurfaceVariant)),
                      ],
                    ),
                    const SizedBox(height: 12),
                    TextField(
                      controller: _textController,
                      minLines: 7,
                      maxLines: 12,
                      onChanged: (_) => setState(() {}),
                      decoration: const InputDecoration(
                        hintText: 'Yahan apna text likho ya paste karo...',
                        border: OutlineInputBorder(),
                        alignLabelWithHint: true,
                      ),
                    ),
                    const SizedBox(height: 10),
                    Wrap(
                      spacing: 14,
                      runSpacing: 6,
                      children: [
                        Text('Characters: $_characterCount',
                            style: Theme.of(context).textTheme.bodySmall),
                        Text('Estimated audio: $duration',
                            style: Theme.of(context).textTheme.bodySmall),
                      ],
                    ),
                    const SizedBox(height: 12),
                    Row(
                      children: [
                        OutlinedButton.icon(
                          onPressed: _textController.text.isEmpty
                              ? null
                              : () {
                                  _textController.clear();
                                  setState(() {});
                                },
                          icon: const Icon(Icons.delete_outline),
                          label: const Text('Clear'),
                        ),
                        const Spacer(),
                        OutlinedButton.icon(
                          onPressed: null,
                          icon: const Icon(Icons.upload_file_outlined),
                          label: const Text('Import TXT / DOCX'),
                        ),
                      ],
                    ),
                  ],
                ),
              ),
            ),
            const SizedBox(height: 12),
            Card(
              child: Padding(
                padding: const EdgeInsets.fromLTRB(16, 12, 16, 16),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text('Voice settings',
                        style: Theme.of(context).textTheme.titleMedium),
                    const SizedBox(height: 8),
                    Row(
                      children: [
                        const Expanded(child: Text('Speaking speed')),
                        Text('${_speed.toStringAsFixed(2)}×',
                            style: Theme.of(context).textTheme.labelLarge),
                      ],
                    ),
                    Slider(
                      value: _speed,
                      min: 0.7,
                      max: 1.3,
                      divisions: 12,
                      label: '${_speed.toStringAsFixed(2)}×',
                      onChanged: (value) => setState(() => _speed = value),
                    ),
                    SwitchListTile(
                      contentPadding: EdgeInsets.zero,
                      title: const Text('Advanced pause settings'),
                      value: _showAdvanced,
                      onChanged: (value) =>
                          setState(() => _showAdvanced = value),
                    ),
                    if (_showAdvanced) ...[
                      _pauseSlider(
                        title: 'Comma pause',
                        value: _commaPauseMs,
                        onChanged: (value) =>
                            setState(() => _commaPauseMs = value),
                      ),
                      _pauseSlider(
                        title: 'Sentence pause',
                        value: _sentencePauseMs,
                        onChanged: (value) =>
                            setState(() => _sentencePauseMs = value),
                      ),
                      _pauseSlider(
                        title: 'Paragraph pause',
                        value: _paragraphPauseMs,
                        onChanged: (value) =>
                            setState(() => _paragraphPauseMs = value),
                      ),
                    ],
                  ],
                ),
              ),
            ),
            const SizedBox(height: 18),
            FilledButton.icon(
              onPressed: null,
              icon: const Icon(Icons.graphic_eq_rounded),
              label: const Padding(
                padding: EdgeInsets.symmetric(vertical: 14),
                child: Text('Awaaz banao'),
              ),
            ),
            const SizedBox(height: 8),
            Text(
              'Offline speech engine is not connected yet. Synthesis will be enabled only after its model, voice assets and runtime pass the license audit.',
              textAlign: TextAlign.center,
              style: Theme.of(context)
                  .textTheme
                  .bodySmall
                  ?.copyWith(color: colors.onSurfaceVariant),
            ),
          ],
        ),
      ),
    );
  }
}
