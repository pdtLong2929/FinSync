import 'package:flutter/material.dart';
import '../core/api_client.dart';
import '../models/finsync_models.dart';
import 'finance_tools_screen.dart';
import 'groups_screen.dart';
import 'profile_screen.dart';
import 'transactions_screen.dart';

class HomeShell extends StatefulWidget {
  const HomeShell({
    super.key,
    required this.api,
    required this.onSignOut,
  });

  final FinSyncApiClient api;
  final VoidCallback onSignOut;

  @override
  State<HomeShell> createState() => _HomeShellState();
}

class _HomeShellState extends State<HomeShell> {
  int _index = 0;
  bool _hideBalances = true;
  bool _loading = true;
  String? _error;
  List<WalletModel> _wallets = const [];
  Map<String, dynamic> _overview = const {};

  @override
  void initState() {
    super.initState();
    _loadOverview();
  }

  Future<void> _loadOverview() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final results = await Future.wait([
        widget.api.getOverview(),
        widget.api.listWallets(),
      ]);
      if (!mounted) return;
      setState(() {
        _overview = results[0] as Map<String, dynamic>;
        _wallets = results[1] as List<WalletModel>;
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

  Widget _buildOverviewTab() {
    final totals = (_overview['totalBalancesByCurrency'] as Map<String, dynamic>?) ?? const {};
    return RefreshIndicator(
      onRefresh: _loadOverview,
      child: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Card(
            shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(24)),
            child: Padding(
              padding: const EdgeInsets.all(20),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      const Text('Personal Net Worth', style: TextStyle(fontWeight: FontWeight.w600)),
                      IconButton(
                        icon: Icon(_hideBalances ? Icons.visibility_off : Icons.visibility),
                        onPressed: () => setState(() => _hideBalances = !_hideBalances),
                      ),
                    ],
                  ),
                  if (_loading)
                    const LinearProgressIndicator()
                  else if (totals.isEmpty)
                    Text(_hideBalances ? '••••' : '0 VND',
                        style: const TextStyle(fontSize: 28, fontWeight: FontWeight.bold))
                  else
                    ...totals.entries.map((e) => Text(
                          '${e.key} ${_hideBalances ? '••••' : e.value}',
                          style: const TextStyle(fontSize: 24, fontWeight: FontWeight.bold),
                        )),
                  if (_error != null) ...[
                    const SizedBox(height: 8),
                    Text(_error!, style: const TextStyle(color: Color(0xFF983861))),
                  ],
                ],
              ),
            ),
          ),
          const SizedBox(height: 16),
          const Text('Wallets', style: TextStyle(fontSize: 16, fontWeight: FontWeight.bold)),
          const SizedBox(height: 8),
          ..._wallets.map(
            (w) => Card(
              child: ListTile(
                title: Text(w.name),
                subtitle: Text('${w.walletType} · ${w.currency}'),
                trailing: Text(_hideBalances ? '••••' : w.balance,
                    style: const TextStyle(fontWeight: FontWeight.bold)),
              ),
            ),
          ),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final titles = ['Overview', 'Transactions', 'Groups', 'Planning & AI', 'Profile'];
    final pages = [
      _buildOverviewTab(),
      TransactionsScreen(api: widget.api),
      GroupsScreen(api: widget.api),
      FinanceToolsScreen(api: widget.api),
      ProfileScreen(api: widget.api, onSignOut: widget.onSignOut),
    ];

    return Scaffold(
      appBar: AppBar(title: Text(titles[_index])),
      body: pages[_index],
      bottomNavigationBar: NavigationBar(
        selectedIndex: _index,
        onDestinationSelected: (idx) => setState(() => _index = idx),
        destinations: const [
          NavigationDestination(icon: Icon(Icons.dashboard_outlined), label: 'Overview'),
          NavigationDestination(icon: Icon(Icons.receipt_long_outlined), label: 'Activity'),
          NavigationDestination(icon: Icon(Icons.groups_outlined), label: 'Groups'),
          NavigationDestination(icon: Icon(Icons.auto_awesome_outlined), label: 'Plan & AI'),
          NavigationDestination(icon: Icon(Icons.person_outline), label: 'Profile'),
        ],
      ),
    );
  }
}
