import 'package:flutter/material.dart';
import '../core/api_client.dart';
import '../models/finsync_models.dart';

class GroupsScreen extends StatefulWidget {
  const GroupsScreen({super.key, required this.api});

  final FinSyncApiClient api;

  @override
  State<GroupsScreen> createState() => _GroupsScreenState();
}

class _GroupsScreenState extends State<GroupsScreen> {
  bool _loading = true;
  String? _statusMessage;
  String? _error;
  List<GroupSummaryModel> _groups = const [];
  GroupBalancesModel? _selectedBalances;

  @override
  void initState() {
    super.initState();
    _loadGroups();
  }

  Future<void> _loadGroups() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final groups = await widget.api.listGroups();
      if (!mounted) return;
      setState(() {
        _groups = groups;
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

  Future<void> _loadBalances(String groupId) async {
    setState(() {
      _statusMessage = null;
      _error = null;
    });
    try {
      final bal = await widget.api.getGroupBalances(groupId);
      if (!mounted) return;
      setState(() => _selectedBalances = bal);
    } catch (e) {
      if (!mounted) return;
      setState(() => _error = e.toString());
    }
  }

  Future<void> _sendReminder(String groupId, DebtSuggestionModel suggestion) async {
    final payerId = int.tryParse(suggestion.payerMemberId);
    final receiverId = int.tryParse(suggestion.receiverMemberId);
    if (payerId == null || receiverId == null) return;
    try {
      final msg = await widget.api.sendDebtReminder(
        groupId: groupId,
        payerMemberId: payerId,
        receiverMemberId: receiverId,
      );
      if (!mounted) return;
      setState(() => _statusMessage = msg);
    } catch (e) {
      if (!mounted) return;
      setState(() => _error = e.toString());
    }
  }

  @override
  Widget build(BuildContext context) {
    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        if (_loading) const LinearProgressIndicator(),
        if (_statusMessage != null)
          Card(
            color: const Color(0xFFE6F6F1),
            child: Padding(
              padding: const EdgeInsets.all(12),
              child: Text(_statusMessage!, style: const TextStyle(color: Color(0xFF146653))),
            ),
          ),
        if (_error != null)
          Text(_error!, style: const TextStyle(color: Color(0xFF983861))),
        const Text('Shared Groups', style: TextStyle(fontSize: 16, fontWeight: FontWeight.bold)),
        const SizedBox(height: 8),
        ..._groups.map(
          (g) => Card(
            child: ListTile(
              title: Text(g.name),
              subtitle: Text('Currency: ${g.currency}'),
              trailing: TextButton(
                onPressed: () => _loadBalances(g.id),
                child: const Text('Balances'),
              ),
            ),
          ),
        ),
        if (_selectedBalances != null) ...[
          const SizedBox(height: 16),
          Text(
            'Suggested Settlements (${_selectedBalances!.currency})',
            style: const TextStyle(fontSize: 16, fontWeight: FontWeight.bold),
          ),
          const SizedBox(height: 8),
          ..._selectedBalances!.suggestions.map(
            (s) => Card(
              child: Padding(
                padding: const EdgeInsets.all(12),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    Text('Payer ${s.payerMemberId} → Receiver ${s.receiverMemberId}'),
                    Text(
                      '${s.amount.currency} ${s.amount.amount}',
                      style: const TextStyle(fontWeight: FontWeight.bold, color: Color(0xFF6255CD)),
                    ),
                    const SizedBox(height: 8),
                    OutlinedButton(
                      onPressed: () => _sendReminder(_selectedBalances!.groupId, s),
                      child: const Text('Send Debt Reminder'),
                    ),
                  ],
                ),
              ),
            ),
          ),
        ],
      ],
    );
  }
}
