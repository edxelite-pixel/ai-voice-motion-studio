import 'package:flutter/material.dart';

class HomePage extends StatefulWidget {
  const HomePage({super.key});

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  final _textController = TextEditingController();
  String _language = 'Hindi';
  bool _showAdvanced = false;

  @override
  void dispose() {
    _textController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final colors = Theme.of(context).colorScheme;
    return Scaffold(
      appBar: AppBar(
        title: const Text('Voice & Motion Studio', style: TextStyle(fontWeight: FontWeight.w700)),
        actions: [IconButton(onPressed: () {}, icon: const Icon(Icons.history_rounded), tooltip: 'History')],
      ),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.fromLTRB(18, 12, 18, 28),
          children: [
            Text('Text to Speech', style: Theme.of(context).textTheme.headlineMedium?.copyWith(fontWeight: FontWeight.bold)),
            const SizedBox(height: 6),
            Text('Hindi aur English text ko awaaz mein badlo.', style: TextStyle(color: colors.onSurfaceVariant)),
            const SizedBox(height: 22),
            Card(child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text('Language', style: Theme.of(context).textTheme.titleMedium),
                const SizedBox(height: 10),
                SegmentedButton<String>(
                  segments: const [
                    ButtonSegment(value: 'Hindi', label: Text('हिन्दी'), icon: Icon(Icons.translate)),
                    ButtonSegment(value: 'English', label: Text('English'), icon: Icon(Icons.language)),
                  ],
                  selected: {_language},
                  onSelectionChanged: (value) => setState(() => _language = value.first),
                ),
              ]),
            )),
            const SizedBox(height: 14),
            Card(child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Row(mainAxisAlignment: MainAxisAlignment.spaceBetween, children: [Text('Your text', style: Theme.of(context).textTheme.titleMedium), Text('${_textController.text.trim().isEmpty ? 0 : _textController.text.trim().split(RegExp(r'\\s+')).length} words', style: TextStyle(color: colors.onSurfaceVariant))]),
                const SizedBox(height: 12),
                TextField(
                  controller: _textController,
                  minLines: 7,
                  maxLines: 12,
                  onChanged: (_) => setState(() {}),
                  decoration: const InputDecoration(hintText: 'Yahan apna text likho ya paste karo...', border: OutlineInputBorder(), alignLabelWithHint: true),
                ),
                const SizedBox(height: 12),
                Row(children: [
                  OutlinedButton.icon(onPressed: () => _textController.clear(), icon: const Icon(Icons.delete_outline), label: const Text('Clear')),
                  const Spacer(),
                  Text('TXT / DOCX import baad mein', style: Theme.of(context).textTheme.bodySmall),
                ]),
              ]),
            )),
            const SizedBox(height: 12),
            Card(child: Column(children: [
              SwitchListTile(title: const Text('Advanced pause settings'), value: _showAdvanced, onChanged: (v) => setState(() => _showAdvanced = v)),
              if (_showAdvanced) const Padding(padding: EdgeInsets.fromLTRB(16, 0, 16, 16), child: Text('Comma, sentence aur paragraph pauses yahan configure honge.')),
            ])),
            const SizedBox(height: 18),
            FilledButton.icon(
              onPressed: null,
              icon: const Icon(Icons.graphic_eq_rounded),
              label: const Padding(padding: EdgeInsets.symmetric(vertical: 14), child: Text('Awaaz banao')),
            ),
            const SizedBox(height: 8),
            Text('Speech engine abhi connect nahi hai. License-verified offline engine milte hi yahan enable hoga.', textAlign: TextAlign.center, style: Theme.of(context).textTheme.bodySmall?.copyWith(color: colors.onSurfaceVariant)),
          ],
        ),
      ),
    );
  }
}
