class Money {
  final String amount;
  final String currency;

  const Money({required this.amount, required this.currency});

  factory Money.fromJson(Map<String, dynamic> json) => Money(
        amount: json['amount']?.toString() ?? '0',
        currency: json['currency']?.toString() ?? 'VND',
      );
}

class UserProfile {
  final String id;
  final String email;
  final String displayName;
  final String? phoneNumber;
  final String defaultCurrency;
  final String role;
  final String status;
  final bool hasAvatar;
  final String? avatarUrl;

  const UserProfile({
    required this.id,
    required this.email,
    required this.displayName,
    this.phoneNumber,
    required this.defaultCurrency,
    required this.role,
    required this.status,
    required this.hasAvatar,
    this.avatarUrl,
  });

  factory UserProfile.fromJson(Map<String, dynamic> json) => UserProfile(
        id: json['id']?.toString() ?? '',
        email: json['email']?.toString() ?? '',
        displayName: json['displayName']?.toString() ?? '',
        phoneNumber: json['phoneNumber']?.toString(),
        defaultCurrency: json['defaultCurrency']?.toString() ?? 'VND',
        role: json['role']?.toString() ?? 'ROLE_USER',
        status: json['status']?.toString() ?? 'ACTIVE',
        hasAvatar: json['hasAvatar'] == true,
        avatarUrl: json['avatarUrl']?.toString(),
      );
}

class WalletModel {
  final String id;
  final String name;
  final String walletType;
  final String currency;
  final String balance;
  final bool archived;

  const WalletModel({
    required this.id,
    required this.name,
    required this.walletType,
    required this.currency,
    required this.balance,
    required this.archived,
  });

  factory WalletModel.fromJson(Map<String, dynamic> json) {
    final bal = json['balance'];
    return WalletModel(
      id: json['id']?.toString() ?? '',
      name: json['name']?.toString() ?? '',
      walletType: json['walletType']?.toString() ?? 'CASH',
      currency: json['currency']?.toString() ?? 'VND',
      balance: bal is Map ? (bal['amount']?.toString() ?? '0') : (bal?.toString() ?? '0'),
      archived: json['archived'] == true,
    );
  }
}

class TransactionModel {
  final String id;
  final String title;
  final String type;
  final String scope;
  final Money amount;
  final String transactionDate;
  final String? note;

  const TransactionModel({
    required this.id,
    required this.title,
    required this.type,
    required this.scope,
    required this.amount,
    required this.transactionDate,
    this.note,
  });

  factory TransactionModel.fromJson(Map<String, dynamic> json) => TransactionModel(
        id: json['id']?.toString() ?? '',
        title: json['title']?.toString() ?? '',
        type: json['type']?.toString() ?? 'EXPENSE',
        scope: json['scope']?.toString() ?? 'PERSONAL',
        amount: Money.fromJson((json['amount'] as Map<String, dynamic>?) ?? const {}),
        transactionDate: json['transactionDate']?.toString() ?? '',
        note: json['note']?.toString(),
      );
}

class BankAlertParseResult {
  final bool accepted;
  final String reason;
  final String source;
  final String direction;
  final String? amount;
  final String? currency;
  final String? maskedAccount;
  final String? referenceCode;
  final String? suggestedNote;

  const BankAlertParseResult({
    required this.accepted,
    required this.reason,
    required this.source,
    required this.direction,
    this.amount,
    this.currency,
    this.maskedAccount,
    this.referenceCode,
    this.suggestedNote,
  });

  factory BankAlertParseResult.fromJson(Map<String, dynamic> json) => BankAlertParseResult(
        accepted: json['accepted'] == true,
        reason: json['reason']?.toString() ?? 'UNKNOWN',
        source: json['source']?.toString() ?? 'BankAlert',
        direction: json['direction']?.toString() ?? 'UNKNOWN',
        amount: json['amount']?.toString(),
        currency: json['currency']?.toString(),
        maskedAccount: json['maskedAccount']?.toString(),
        referenceCode: json['referenceCode']?.toString(),
        suggestedNote: json['suggestedNote']?.toString(),
      );
}

class GroupSummaryModel {
  final String id;
  final String name;
  final String currency;
  final bool archived;

  const GroupSummaryModel({
    required this.id,
    required this.name,
    required this.currency,
    required this.archived,
  });

  factory GroupSummaryModel.fromJson(Map<String, dynamic> json) => GroupSummaryModel(
        id: json['id']?.toString() ?? '',
        name: json['name']?.toString() ?? '',
        currency: json['currency']?.toString() ?? 'VND',
        archived: json['archived'] == true,
      );
}

class DebtSuggestionModel {
  final String payerMemberId;
  final String receiverMemberId;
  final Money amount;

  const DebtSuggestionModel({
    required this.payerMemberId,
    required this.receiverMemberId,
    required this.amount,
  });

  factory DebtSuggestionModel.fromJson(Map<String, dynamic> json) => DebtSuggestionModel(
        payerMemberId: json['payerMemberId']?.toString() ?? '',
        receiverMemberId: json['receiverMemberId']?.toString() ?? '',
        amount: Money.fromJson((json['amount'] as Map<String, dynamic>?) ?? const {}),
      );
}

class GroupBalancesModel {
  final String groupId;
  final String currency;
  final List<DebtSuggestionModel> suggestions;

  const GroupBalancesModel({
    required this.groupId,
    required this.currency,
    required this.suggestions,
  });

  factory GroupBalancesModel.fromJson(Map<String, dynamic> json) => GroupBalancesModel(
        groupId: json['groupId']?.toString() ?? '',
        currency: json['currency']?.toString() ?? 'VND',
        suggestions: (json['suggestions'] as List<dynamic>? ?? const [])
            .map((e) => DebtSuggestionModel.fromJson(e as Map<String, dynamic>))
            .toList(),
      );
}

class BudgetModel {
  final String id;
  final String categoryName;
  final String currency;
  final String limitAmount;
  final String spentAmount;
  final String status;

  const BudgetModel({
    required this.id,
    required this.categoryName,
    required this.currency,
    required this.limitAmount,
    required this.spentAmount,
    required this.status,
  });

  factory BudgetModel.fromJson(Map<String, dynamic> json) => BudgetModel(
        id: json['id']?.toString() ?? '',
        categoryName: json['categoryName']?.toString() ?? 'Category',
        currency: json['currency']?.toString() ?? 'VND',
        limitAmount: json['limitAmount']?.toString() ?? '0',
        spentAmount: json['spentAmount']?.toString() ?? '0',
        status: json['status']?.toString() ?? 'OK',
      );
}

class NotificationModel {
  final String id;
  final String type;
  final String title;
  final String body;
  final bool isRead;
  final String? budgetId;
  final String? groupId;

  const NotificationModel({
    required this.id,
    required this.type,
    required this.title,
    required this.body,
    required this.isRead,
    this.budgetId,
    this.groupId,
  });

  factory NotificationModel.fromJson(Map<String, dynamic> json) => NotificationModel(
        id: json['id']?.toString() ?? '',
        type: json['type']?.toString() ?? '',
        title: json['title']?.toString() ?? '',
        body: json['body']?.toString() ?? '',
        isRead: json['readAt'] != null,
        budgetId: json['budgetId']?.toString(),
        groupId: json['groupId']?.toString(),
      );
}
