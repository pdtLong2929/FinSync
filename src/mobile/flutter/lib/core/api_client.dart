import 'dart:convert';
import 'dart:typed_data';
import 'package:http/http.dart' as http;
import '../models/finsync_models.dart';

class FinSyncApiException implements Exception {
  final int statusCode;
  final String message;

  FinSyncApiException(this.statusCode, this.message);

  @override
  String toString() => message;
}

class FinSyncApiClient {
  static const String defaultBaseUrl = String.fromEnvironment(
    'FINSYNC_API_BASE_URL',
    defaultValue: 'http://10.0.2.2:8080/api/',
  );

  final String baseUrl;
  final http.Client _client;
  String? _token;

  FinSyncApiClient({
    String? baseUrl,
    http.Client? client,
  })  : baseUrl = (baseUrl ?? defaultBaseUrl).endsWith('/')
            ? (baseUrl ?? defaultBaseUrl)
            : '${baseUrl ?? defaultBaseUrl}/',
        _client = client ?? http.Client();

  bool get isAuthenticated => _token != null && _token!.isNotEmpty;

  void clearSession() {
    _token = null;
  }

  Uri _uri(String path, [Map<String, String>? query]) {
    final cleaned = path.startsWith('/') ? path.substring(1) : path;
    final parsed = Uri.parse('$baseUrl$cleaned');
    return query == null ? parsed : parsed.replace(queryParameters: query);
  }

  Map<String, String> _headers({bool json = true}) => {
        if (json) 'Content-Type': 'application/json',
        if (_token != null) 'Authorization': 'Bearer $_token',
      };

  dynamic _decode(http.Response res) {
    final bodyText = utf8.decode(res.bodyBytes);
    final decoded = bodyText.isEmpty ? null : jsonDecode(bodyText);
    if (res.statusCode >= 200 && res.statusCode < 300) {
      return decoded;
    }
    String message = 'Request failed (${res.statusCode})';
    if (decoded is Map<String, dynamic>) {
      message = decoded['detail']?.toString() ??
          decoded['message']?.toString() ??
          message;
    }
    if (res.statusCode == 403 && message.toLowerCase().contains('locked')) {
      _token = null;
    }
    throw FinSyncApiException(res.statusCode, message);
  }

  Future<void> login(String email, String password) async {
    final res = await _client.post(
      _uri('v1/auth/login'),
      headers: _headers(),
      body: jsonEncode({'email': email.trim(), 'password': password}),
    );
    final data = _decode(res) as Map<String, dynamic>;
    _token = data['accessToken']?.toString();
  }

  Future<void> register(String email, String password, String displayName) async {
    final res = await _client.post(
      _uri('v1/auth/register'),
      headers: _headers(),
      body: jsonEncode({
        'email': email.trim(),
        'password': password,
        'displayName': displayName.trim(),
      }),
    );
    final data = _decode(res) as Map<String, dynamic>;
    _token = data['accessToken']?.toString();
  }

  Future<UserProfile> getMyProfile() async {
    final res = await _client.get(_uri('v1/users/me'), headers: _headers());
    return UserProfile.fromJson(_decode(res) as Map<String, dynamic>);
  }

  Future<UserProfile> updateMyProfile({
    required String displayName,
    String? phoneNumber,
    required String defaultCurrency,
  }) async {
    final res = await _client.put(
      _uri('v1/users/me'),
      headers: _headers(),
      body: jsonEncode({
        'displayName': displayName.trim(),
        'phoneNumber': phoneNumber?.trim().isEmpty == true ? null : phoneNumber?.trim(),
        'defaultCurrency': defaultCurrency,
      }),
    );
    return UserProfile.fromJson(_decode(res) as Map<String, dynamic>);
  }

  Future<UserProfile> uploadAvatar(Uint8List bytes, String fileName) async {
    final request = http.MultipartRequest('POST', _uri('v1/users/me/avatar'));
    if (_token != null) request.headers['Authorization'] = 'Bearer $_token';
    request.files.add(http.MultipartFile.fromBytes('file', bytes, filename: fileName));
    final streamed = await request.send();
    final res = await http.Response.fromStream(streamed);
    return UserProfile.fromJson(_decode(res) as Map<String, dynamic>);
  }

  Future<void> changePassword(String currentPassword, String newPassword) async {
    final res = await _client.post(
      _uri('v1/users/me/change-password'),
      headers: _headers(),
      body: jsonEncode({'currentPassword': currentPassword, 'newPassword': newPassword}),
    );
    _decode(res);
  }

  Future<Map<String, dynamic>> getOverview() async {
    final res = await _client.get(_uri('v1/wallets/overview'), headers: _headers());
    return _decode(res) as Map<String, dynamic>;
  }

  Future<List<WalletModel>> listWallets({bool includeArchived = false}) async {
    final res = await _client.get(
      _uri('v1/wallets', {'includeArchived': includeArchived.toString()}),
      headers: _headers(),
    );
    final list = _decode(res) as List<dynamic>;
    return list.map((e) => WalletModel.fromJson(e as Map<String, dynamic>)).toList();
  }

  Future<List<TransactionModel>> listTransactions() async {
    final res = await _client.get(_uri('v1/transactions', {'size': '25'}), headers: _headers());
    final data = _decode(res) as Map<String, dynamic>;
    final items = data['items'] as List<dynamic>? ?? const [];
    return items.map((e) => TransactionModel.fromJson(e as Map<String, dynamic>)).toList();
  }

  Future<BankAlertParseResult> parseBankAlert(String source, String text) async {
    final res = await _client.post(
      _uri('v1/notifications/parse-bank-alert'),
      headers: _headers(),
      body: jsonEncode({'source': source, 'text': text}),
    );
    return BankAlertParseResult.fromJson(_decode(res) as Map<String, dynamic>);
  }

  Future<List<GroupSummaryModel>> listGroups() async {
    final res = await _client.get(_uri('v1/groups'), headers: _headers());
    final list = _decode(res) as List<dynamic>;
    return list.map((e) => GroupSummaryModel.fromJson(e as Map<String, dynamic>)).toList();
  }

  Future<GroupBalancesModel> getGroupBalances(String groupId) async {
    final res = await _client.get(_uri('v1/groups/$groupId/balances'), headers: _headers());
    return GroupBalancesModel.fromJson(_decode(res) as Map<String, dynamic>);
  }

  Future<String> sendDebtReminder({
    required String groupId,
    required int payerMemberId,
    required int receiverMemberId,
  }) async {
    final res = await _client.post(
      _uri('v1/groups/$groupId/balances/remind'),
      headers: _headers(),
      body: jsonEncode({
        'payerMemberId': payerMemberId,
        'receiverMemberId': receiverMemberId,
      }),
    );
    final data = _decode(res) as Map<String, dynamic>;
    return data['message']?.toString() ?? 'Reminder sent.';
  }

  Future<List<BudgetModel>> listBudgets({String currency = 'VND'}) async {
    final res = await _client.get(
      _uri('v1/budgets', {'currency': currency}),
      headers: _headers(),
    );
    final list = _decode(res) as List<dynamic>;
    return list.map((e) => BudgetModel.fromJson(e as Map<String, dynamic>)).toList();
  }

  Future<List<NotificationModel>> listNotifications() async {
    final res = await _client.get(_uri('v1/notifications'), headers: _headers());
    final data = _decode(res) as Map<String, dynamic>;
    final items = data['items'] as List<dynamic>? ?? const [];
    return items.map((e) => NotificationModel.fromJson(e as Map<String, dynamic>)).toList();
  }

  Future<Map<String, dynamic>> getLatestAnalysis() async {
    final res = await _client.get(_uri('v1/analysis/reports/latest'), headers: _headers());
    return _decode(res) as Map<String, dynamic>;
  }

  Future<Map<String, dynamic>> generateAnalysis({String currency = 'VND'}) async {
    final res = await _client.post(
      _uri('v1/analysis/reports/generate'),
      headers: _headers(),
      body: jsonEncode({'currency': currency}),
    );
    return _decode(res) as Map<String, dynamic>;
  }
}
