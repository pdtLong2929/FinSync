import 'package:flutter/material.dart';
import '../core/api_client.dart';
import '../models/finsync_models.dart';

class FinanceToolsScreen extends StatefulWidget {
  const FinanceToolsScreen({super.key, required this.api});

  final FinSyncApiClient api;

  @override
  State<FinanceToolsScreen> createState() => _FinanceToolsScreenState();
}

class _FinanceToolsScreenState extends State<FinanceToolsScreen> {
  bool _loading = true;
  String? _error;
  List<BudgetModel> _budgets = const [];
  List<NotificationModel> _notifications = const [];
  Map<String, dynamic>? _analysis;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final budgets = await widget.api.listBudgets();
      final notifications = await widget.api.listNotifications();
      Map<String, dynamic>? analysis;
      try {
        analysis = await widget.api.getLatestAnalysis();
      } catch (_) {}
      if (!mounted) return;
      setState(() {
        _budgets = budgets;
        _notifications = notifications;
        _analysis = analysis;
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

  Future<void> _generateAi() async {
    setState(() => _loading = true);
    try {
      final report = await widget.api.generateAnalysis();
      if (!mounted) return;
      setState(() {
        _analysis = report;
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

  @override
  Widget build(BuildContext context) {
    return RefreshIndicator(
      onRefresh: _load,
      child: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          if (_loading) const LinearProgressIndicator(),
          if (_error != null) Text(_error!, style: const TextStyle(color: Color(0xFF983861))),
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  const Text('AI Financial Advisor', style: TextStyle(fontWeight: FontWeight.bold)),
                  const SizedBox(height: 6),
                  Text(_analysis?['summary']?.toString() ?? 'No AI insight report generated yet.'),
                  const SizedBox(height: 8),
                  FilledButton(onPressed: _generateAi, child: const Text('Generate AI Analysis')),
                ],
              ),
            ),
          ),
          const SizedBox(height: 16),
          const Text('Budgets', style: TextStyle(fontSize: 16, fontWeight: FontWeight.bold)),
          ..._budgets.map(
            (b) => Card(
              child: ListTile(
                title: Text(b.categoryName),
                subtitle: Text('${b.spentAmount} / ${b.limitAmount} ${b.currency}'),
                trailing: Text(b.status),
              ),
            ),
          ),
          const SizedBox(height: 16),
          const Text('Notifications', style: TextStyle(fontSize: 16, fontWeight: FontWeight.bold)),
          ..._notifications.map(
            (n) => Card(
              child: ListTile(
                title: Text(n.title),
                subtitle: Text(n.body),
                trailing: Icon(n.isRead ? Icons.done_all : Icons.mark_email_unread_outlined),
              ),
            ),
          ),
        ],
      ),
    );
  }
}
