import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:webview_flutter/webview_flutter.dart';

void main() { WidgetsFlutterBinding.ensureInitialized(); runApp(const JonaApp()); }
class JonaApp extends StatelessWidget {
  const JonaApp({super.key});
  @override
  Widget build(BuildContext context) => MaterialApp(title: 'Jona', debugShowCheckedModeBanner: false, theme: ThemeData.dark().copyWith(scaffoldBackgroundColor: Colors.black), home: const JonaHome());
}
class JonaHome extends StatefulWidget {
  const JonaHome({super.key});
  @override
  State<JonaHome> createState() => _JonaHomeState();
}
class _JonaHomeState extends State<JonaHome> {
  late final WebViewController controller;
  static const files = MethodChannel('jona/files');
  bool busy = false;
  @override
  void initState() {
    super.initState();
    controller = WebViewController()
      ..setJavaScriptMode(JavaScriptMode.unrestricted)
      ..setBackgroundColor(Colors.black)
      ..addJavaScriptChannel('JonaClipboard', onMessageReceived: (message) async {
        try { await Clipboard.setData(ClipboardData(text: message.message)); notify('Copied to clipboard'); }
        catch (_) { notify('Could not copy to clipboard.'); }
      })
      ..addJavaScriptChannel('JonaFiles', onMessageReceived: (message) => handleFile(message.message))
      ..loadFlutterAsset('assets/index.html');
  }
  void notify(String message) { if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(message))); }
  // Android WebView can return JS strings either raw or JSON-quoted.
  String bridgeString(Object result) {
    final value = result.toString();
    try { final decoded = jsonDecode(value); if (decoded is String) return decoded; } catch (_) {}
    return value;
  }
  Map<String, dynamic> decodeBridgeMap(Object result) {
    final decoded = jsonDecode(bridgeString(result));
    if (decoded is! Map) throw const FormatException('Unexpected response from the import preview.');
    return Map<String, dynamic>.from(decoded);
  }
  Future<void> handleFile(String message) async {
    if (busy) { notify('Please wait for the current file operation.'); return; }
    if (mounted) setState(() => busy = true);
    else return;
    try {
      final request = jsonDecode(message) as Map<String, dynamic>;
      if (request['action'] == 'media') {
        final side = request['side'];
        try {
          final media = await files.invokeMapMethod<String, dynamic>('media', {'kind': request['kind']});
          final payload = {...?media, 'side': side};
          await controller.runJavaScript('jonaMediaResult(${jsonEncode(jsonEncode(payload))})');
        } catch (e) {
          final payload = {'side': side, 'error': e is PlatformException ? (e.message ?? 'Media unavailable') : e.toString()};
          await controller.runJavaScript('jonaMediaResult(${jsonEncode(jsonEncode(payload))})');
        }
      } else if (request['action'] == 'export') {
        final ok = await files.invokeMethod<bool>('save', {'name': request['name'] ?? 'jona-backup-${DateTime.now().toIso8601String().substring(0,10)}.json', 'mime': request['mime'] ?? 'application/json', 'share': request['share'] == true, 'data': request['data']});
        notify(ok == true ? 'File exported successfully.' : 'Export cancelled.');
      } else if (request['action'] == 'import') {
        final format = request['format'] as String?;
        final raw = await files.invokeMethod<String>('open', {'format': format});
        if (raw == null) { notify('Import cancelled.'); return; }
        final clean = raw.replaceFirst(RegExp(r'^\uFEFF'), '');
        dynamic parsed;
        try { parsed = jsonDecode(clean); } catch (_) { parsed = null; }
        if (format == 'text' || (format == null && parsed == null && !clean.trimLeft().startsWith('{'))) {
          if (parsed != null || clean.trimLeft().startsWith('{')) {
            throw const FormatException('Choose a TSV, TXT or CSV text export, not a JSON or APKG backup.');
          }
          final encodedText = jsonEncode(clean);
          final preview = await controller.runJavaScriptReturningResult('jonaInspectText($encodedText)');
          final info = decodeBridgeMap(preview);
          if (info['error'] != null) throw FormatException(info['error'].toString());
          if (!mounted) return;
          final confirmed = await showDialog<bool>(
            context: context,
            builder: (ctx) => AlertDialog(
              title: const Text('Import text cards?'),
              content: Text('${info['count']} cards found. Front and Back will be merged into the collection. Duplicate cards are skipped. Existing cards are not replaced.'),
              actions: [
                TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Cancel')),
                TextButton(onPressed: () => Navigator.pop(ctx, true), child: const Text('Import')),
              ],
            ),
          );
          if (confirmed != true) { notify('Import cancelled.'); return; }
          final result = await controller.runJavaScriptReturningResult('jonaImportText($encodedText)');
          notify(bridgeString(result));
          return;
        }
        if (parsed == null) throw const FormatException('Invalid backup. Select a supported JSON, APKG or text file.');
        if (format == 'json' && parsed is Map && parsed['ankiImport'] == true) {
          throw const FormatException('This is an Anki package. Choose Anki deck (.apkg).');
        }
        if (format == 'apkg' && !(parsed is Map && parsed['ankiImport'] == true)) {
          throw const FormatException('Choose a supported Anki APKG deck.');
        }
        if (parsed is Map && parsed['ankiImport'] == true) {
          final count = (parsed['cards'] as List).length;
          final skipped = parsed['skipped'];
          final skippedMedia = parsed['skippedMedia'] ?? 0;
          if (count == 0) { notify('No supported basic cards found. Skipped: $skipped.'); return; }
          if (!mounted) return;
          final confirmed = await showDialog<bool>(context: context, builder: (ctx) => AlertDialog(title: const Text('Import Anki cards?'), content: Text('$count supported cards, $skipped unsupported cards skipped. Cards are merged as new; supported images and basic formatting are retained; Anki scheduling is not preserved. $skippedMedia media files are unsupported, missing or above the image budget.'), actions: [TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Cancel')), TextButton(onPressed: () => Navigator.pop(ctx, true), child: const Text('Import'))]));
          if (confirmed != true) return;
          final encoded = jsonEncode(jsonEncode(parsed));
          final result = await controller.runJavaScriptReturningResult('jonaMergeAnki($encoded)');
          notify(bridgeString(result));
          return;
        }
        final encoded = jsonEncode(jsonEncode(parsed));
        final validation = await controller.runJavaScriptReturningResult('jonaValidateBackup($encoded)');
        if (validation.toString() != 'true') throw const FormatException('Invalid Jona backup. No data changed.');
        if (!mounted) return;
        final confirmed = await showDialog<bool>(context: context, builder: (ctx) => AlertDialog(title: const Text('Restore Jona backup?'), content: const Text('This replaces all current decks, cards, settings and review history. Export your current data first if you need it.'), actions: [TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Cancel')), TextButton(onPressed: () => Navigator.pop(ctx, true), child: const Text('Replace'))]));
        if (confirmed != true) { notify('Import cancelled.'); return; }
        final applied = await controller.runJavaScriptReturningResult('jonaRestoreBackup($encoded)');
        if (applied.toString() != 'true') throw const FormatException('Restore failed. Check available storage.');
        notify('Backup imported successfully.');
      }
    } catch (e) { notify('File operation failed: ${e is PlatformException ? e.message : e}'); }
    finally { if (mounted) setState(() => busy = false); else busy = false; }
  }
  @override
  Widget build(BuildContext context) => Scaffold(body: SafeArea(child: Column(children: [if (busy) const LinearProgressIndicator(minHeight: 3), Expanded(child: WebViewWidget(controller: controller))])));
}
