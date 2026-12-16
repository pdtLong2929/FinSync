import 'package:flutter_test/flutter_test.dart';
import 'package:finsync_mobile/main.dart';

void main() {
  testWidgets('FinSync Flutter renders auth screen when unauthenticated', (WidgetTester tester) async {
    await tester.pumpWidget(FinSyncFlutterApp());
    expect(find.text('FinSync'), findsOneWidget);
    expect(find.text('Sign In'), findsOneWidget);
  });
}
