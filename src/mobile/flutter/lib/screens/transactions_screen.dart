import 'package:flutter/material.dart';
import '../core/api_client.dart';
import '../models/finsync_models.dart';

class TransactionsScreen extends StatefulWidget {
  const TransactionsScreen({super.key, required this.api});

  final FinSyncApiClient api;

  @override
  State<TransactionsScreen> createState() => _TransactionsScreenState();
}

class _TransactionsScreenState extends State<TransactionsScreen> {
  final _sourceController = TextEditingController(text: 'Vietcombank');
  final _smsController = TextEditingController();
  bool _loading = true;
  bool _parsing = false;
  String? _error;
  BankAlertParseResult? _parsed;
  List<TransactionModel> _items = const [];

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _sourceController.dispose();
    _smsController.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final list = await widget.api.listTransactions();
      if (!mounted) return;
      setState(() {
        _items = list;
        _loading = false;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _loading = false;
        _error = e.toString();
      });
    }
  }

  Future<void> _parseAlert() async {
    if (_smsController.text.trim().isEmpty) return;
    setState(() {
      _parsing = true;
      _error = null;
    });
    try {
      final res = await widget.api.parseBankAlert(_sourceController.text, _smsController.text);
      if (!mounted) return;
      setState(() {
        _parsed = res;
        _parsing = false;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _parsing = false;
        _error = e.toString();
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    return RefreshIndicator(
      onRefresh: _load,
      child: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  const Text(
                    'Bank Alert Parser (Manual Review Draft)',
                    style: TextStyle(fontWeight: FontWeight.bold),
                  ),
                  const SizedBox(height: 8),
                  TextField(
                    controller: _sourceController,
                    decoration: const InputDecoration(labelText: 'Bank / Source'),
                  ),
                  const SizedBox(height: 8),
                  TextField(
                    controller: _smsController,
                    maxLines: 3,
                    decoration: const InputDecoration(labelText: 'Paste bank SMS or notification text'),
                  ),
                  const SizedBox(height: 10),
                  FilledButton(
                    onPressed: _parsing ? null : _parseAlert,
                    child: Text(_parsing ? 'Parsing...' : 'Parse Alert'),
                  ),
                  if (_parsed != null) ...[
                    const SizedBox(height: 10),
                    Text(
                      _parsed!.accepted
                          ? '${_parsed!.direction}: ${_parsed!.currency ?? "VND"} ${_parsed!.amount ?? ""}'
                          : 'Ignored: ${_parsed!.reason}',
                      style: const TextStyle(fontWeight: FontWeight.w600),
                    ),
                    if (_parsed!.suggestedNote != null) Text(_parsed!.suggestedNote!),
                  ],
                ],
              ),
            ),
          ),
          const SizedBox(height: 16),
          const Text('Recent Transactions', style: TextStyle(fontSize: 16, fontWeight: FontWeight.bold)),
          const SizedBox(height: 8),
          if (_loading) const LinearProgressIndicator(),
          if (_error != null) Text(_error!, style: const TextStyle(color: Color(0xFF983861))),
          ..._items.map(
            (tx) => Card(
              child: ListTile(
                title: Text(tx.title),
                subtitle: Text('${tx.type} · ${tx.transactionDate}'),
                trailing: Text('${tx.amount.currency} ${tx.amount.amount}',
                    style: const TextStyle(fontWeight: FontWeight.bold)),
              ),
            ),
          ),
        ],
      ),
    );
  }
}
