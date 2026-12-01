import 'dart:async';
import 'dart:ui' show Tristate;

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:xmas_button/main.dart';

const _readiness = MethodChannel('xmas_button/readiness');
const _permissions = MethodChannel('flutter.baseflow.com/permissions/methods');

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  group('readiness status', () {
    late int startCount;
    late Map<String, dynamic>? startResult;
    late Object? startError;
    late Future<Map<String, dynamic>?> Function()? snapshotResult;
    late Map<String, dynamic> mediaSnapshot;
    late List<MethodCall> mediaCommands;
    late bool playAvailable;
    late bool playAccepted;
    late bool permissionGranted;

    setUp(() {
      startCount = 0;
      startResult = {
        'status': 'Starting',
        'detail': 'Starting readiness service',
      };
      startError = null;
      snapshotResult = () async => {
        'status': 'Inactive',
        'detail': 'Tap Set up button to begin',
      };
      mediaSnapshot = {
        'status': 'Inactive',
        'detail': 'Tap Set up button to begin',
        'catalog': [
          {'index': 0, 'title': 'Jingle Bells'},
          {'index': 1, 'title': 'Deck the Halls'},
        ],
        'trackIndex': 0,
        'playerPhase': 'UNAVAILABLE',
        'playing': false,
        'transportAvailable': false,
        'trackError': null,
      };
      mediaCommands = [];
      playAvailable = true;
      playAccepted = true;
      permissionGranted = true;

      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        ..setMockMethodCallHandler(_permissions, (call) async {
          if (call.method == 'requestPermissions') {
            final requested = (call.arguments as List).cast<int>();
            return {
              for (final permission in requested)
                permission: permissionGranted ? 1 : 0,
            };
          }
          if (call.method == 'checkPermissionStatus') return 1;
          return null;
        })
        ..setMockMethodCallHandler(_readiness, (call) async {
          switch (call.method) {
            case 'environment':
              return {'apiLevel': 28, 'locationServicesEnabled': true};
            case 'snapshot':
              return snapshotResult!();
            case 'start':
              startCount++;
              if (startError != null) throw startError!;
              return startResult;
            case 'openLocationSettings':
              return null;
            case 'select':
              mediaCommands.add(call);
              mediaSnapshot = {
                ...mediaSnapshot,
                'trackIndex': (call.arguments as Map)['index'],
                'playerPhase': 'PREPARED',
                'accepted': true,
                'available': true,
              };
              return mediaSnapshot;
            case 'play':
              mediaCommands.add(call);
              mediaSnapshot = {
                ...mediaSnapshot,
                'playing': playAccepted,
                'accepted': playAccepted,
                'available': playAvailable,
              };
              return mediaSnapshot;
            case 'pause':
              mediaCommands.add(call);
              mediaSnapshot = {
                ...mediaSnapshot,
                'playing': false,
                'accepted': true,
                'available': true,
              };
              return mediaSnapshot;
            case 'stop':
              mediaCommands.add(call);
              mediaSnapshot = {
                ...mediaSnapshot,
                'trackIndex': 0,
                'playing': false,
                'accepted': true,
                'available': true,
              };
              return mediaSnapshot;
            default:
              return null;
          }
        });
    });

    tearDown(() {
      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
        ..setMockMethodCallHandler(_permissions, null)
        ..setMockMethodCallHandler(_readiness, null);
    });

    testWidgets(
      'does not mark a start acknowledgment or intermediate snapshots ready',
      (tester) async {
        await tester.pumpWidget(const XmasButtonApp());
        await tester.pumpAndSettle();
        await tester.tap(find.text('Set up button'));
        await tester.pumpAndSettle();

        expect(startCount, 1);
        expect(find.text('Starting'), findsOneWidget);
        expect(find.text('Ready'), findsNothing);

        for (final state in [
          {'status': 'Scanning', 'detail': 'Looking for Xmas Button'},
          {'status': 'Connecting', 'detail': 'Connecting to Xmas Button'},
          {
            'status': 'Subscribing',
            'detail': 'Confirming button notifications',
          },
          {'status': 'Preparing', 'detail': 'Preparing offline track'},
        ]) {
          await _emitState(state);
          await tester.pump();
          expect(find.text(state['status']!), findsOneWidget);
          expect(find.text('Ready'), findsNothing);
        }

        await _emitState({
          'status': 'Ready',
          'detail': 'Button connected · track ready offline',
        });
        await tester.pump();
        expect(find.text('Ready'), findsOneWidget);
      },
    );

    testWidgets('shows native start errors and allows an explicit retry', (
      tester,
    ) async {
      startError = PlatformException(
        code: 'service_start_failed',
        message: 'Foreground promotion failed',
      );
      await tester.pumpWidget(const XmasButtonApp());
      await tester.pumpAndSettle();
      await tester.tap(find.text('Set up button'));
      await tester.pumpAndSettle();

      expect(find.text('Setup failed'), findsOneWidget);
      expect(find.text('Foreground promotion failed'), findsOneWidget);
      expect(find.text('Ready'), findsNothing);

      startError = null;
      await tester.tap(find.text('Retry setup'));
      await tester.pumpAndSettle();
      expect(startCount, 2);
      expect(find.text('Starting'), findsOneWidget);
    });

    testWidgets(
      'permission recovery keeps the native playlist through resume',
      (tester) async {
        permissionGranted = false;
        mediaSnapshot = {
          ...mediaSnapshot,
          'status': 'Inactive',
          'detail': 'Tap Set up button to begin',
        };
        snapshotResult = () async => mediaSnapshot;
        await tester.pumpWidget(const XmasButtonApp());
        await tester.pumpAndSettle();
        await tester.tap(find.text('Set up button'));
        await tester.pumpAndSettle();

        expect(find.text('Permission needed'), findsOneWidget);
        expect(find.text('Jingle Bells'), findsNWidgets(2));
        expect(find.text('Deck the Halls'), findsOneWidget);

        tester.binding.handleAppLifecycleStateChanged(
          AppLifecycleState.resumed,
        );
        await tester.pumpAndSettle();
        expect(find.text('Permission needed'), findsOneWidget);
        expect(find.text('Jingle Bells'), findsNWidgets(2));
        expect(find.text('Deck the Halls'), findsOneWidget);
      },
    );

    testWidgets('clears Ready after link loss and refreshes an attached page', (
      tester,
    ) async {
      snapshotResult = () async => {
        'status': 'Ready',
        'detail': 'Button connected · track ready offline',
        'transportAvailable': true,
      };
      await tester.pumpWidget(const XmasButtonApp());
      await tester.pumpAndSettle();
      expect(find.text('Ready'), findsOneWidget);
      expect(startCount, 0);

      await _emitState({'status': 'Error', 'detail': 'Button disconnected'});
      await tester.pump();
      expect(find.text('Error'), findsOneWidget);
      expect(find.text('Ready'), findsNothing);
      expect(find.text('Button disconnected'), findsOneWidget);
      expect(find.text('Close and reopen Xmas Button.'), findsNothing);
      expect(find.text('Close and reopen Xmas Button.'), findsNothing);

      await tester.tap(find.text('Retry setup'));
      await tester.pumpAndSettle();
      expect(startCount, 1);
      expect(find.text('Starting'), findsOneWidget);
    });

    testWidgets(
      'does not let a late stale snapshot overwrite a newer native error',
      (tester) async {
        final snapshot = Completer<Map<String, dynamic>?>();
        snapshotResult = () => snapshot.future;
        await tester.pumpWidget(const XmasButtonApp());

        await _emitState({
          'status': 'Error',
          'detail': 'CCCD subscription failed',
        });
        await tester.pump();
        snapshot.complete({
          'status': 'Scanning',
          'detail': 'Looking for Xmas Button',
        });
        await tester.pumpAndSettle();

        expect(find.text('Error'), findsOneWidget);
        expect(find.text('CCCD subscription failed'), findsOneWidget);
        expect(find.text('Scanning'), findsNothing);
      },
    );

    testWidgets('treats a missing start result as a retryable failure', (
      tester,
    ) async {
      startResult = null;
      await tester.pumpWidget(const XmasButtonApp());
      await tester.pumpAndSettle();
      await tester.tap(find.text('Set up button'));
      await tester.pumpAndSettle();

      expect(find.text('Setup failed'), findsOneWidget);
      expect(find.text('Ready'), findsNothing);
      expect(find.text('Retry setup'), findsOneWidget);
    });

    testWidgets(
      'renders native catalog before setup and dispatches confirmed media commands',
      (tester) async {
        snapshotResult = () async => mediaSnapshot;
        await tester.pumpWidget(const XmasButtonApp());
        await tester.pumpAndSettle();

        expect(find.text('Jingle Bells'), findsNWidgets(2));
        expect(find.text('Deck the Halls'), findsOneWidget);
        expect(find.text('Play'), findsOneWidget);
        expect(
          tester.widget<FilledButton>(find.byType(FilledButton)).onPressed,
          isNull,
        );
        expect(
          tester
              .getSemantics(find.text('Jingle Bells').last)
              .flagsCollection
              .isSelected,
          Tristate.isTrue,
        );

        mediaSnapshot = {
          ...mediaSnapshot,
          'status': 'Scanning',
          'detail': 'Looking for Xmas Button',
          'transportAvailable': true,
          'playerPhase': 'PREPARED',
        };
        await _emitState(mediaSnapshot);
        await tester.pump();
        await tester.ensureVisible(find.text('Deck the Halls'));
        await tester.tap(find.text('Deck the Halls'));
        await tester.pumpAndSettle();
        expect(mediaCommands.map((call) => call.method), ['select']);
        expect((mediaCommands.single.arguments as Map)['index'], 1);
        expect(find.text('Deck the Halls'), findsNWidgets(2));
        expect(
          tester
              .getSemantics(find.text('Deck the Halls').last)
              .flagsCollection
              .isSelected,
          Tristate.isTrue,
        );

        await tester.ensureVisible(find.text('Play'));
        await tester.tap(find.text('Play'));
        await tester.pumpAndSettle();
        expect(mediaCommands.map((call) => call.method), ['select', 'play']);
        expect(find.text('Pause'), findsOneWidget);

        await tester.tap(find.text('Pause'));
        await tester.pumpAndSettle();
        expect(mediaCommands.map((call) => call.method), [
          'select',
          'play',
          'pause',
        ]);
        await tester.tap(find.text('Stop'));
        await tester.pumpAndSettle();
        expect(mediaCommands.map((call) => call.method), [
          'select',
          'play',
          'pause',
          'stop',
        ]);
        expect(
          tester
              .getSemantics(find.text('Jingle Bells').last)
              .flagsCollection
              .isSelected,
          Tristate.isTrue,
        );
      },
    );

    testWidgets('shows the approved empty playlist recovery state', (
      tester,
    ) async {
      mediaSnapshot = {
        ...mediaSnapshot,
        'catalog': <Map<String, dynamic>>[],
        'status': 'Error',
        'detail': 'Button disconnected',
      };
      snapshotResult = () async => mediaSnapshot;
      await tester.pumpWidget(const XmasButtonApp());
      await tester.pump();

      expect(find.text('No songs available'), findsOneWidget);
      expect(
        find.text(
          'The bundled playlist could not be loaded. Restart the app to try again.',
        ),
        findsOneWidget,
      );
      expect(
        tester.widget<FilledButton>(find.byType(FilledButton)).onPressed,
        isNull,
      );
    });

    testWidgets('keeps duplicate labels independently selectable by index', (
      tester,
    ) async {
      mediaSnapshot = {
        ...mediaSnapshot,
        'catalog': [
          {'index': 0, 'title': 'Carol of the Bells'},
          {'index': 1, 'title': 'Carol of the Bells'},
        ],
        'trackIndex': 1,
        'status': 'Ready',
        'transportAvailable': true,
        'playerPhase': 'PREPARED',
      };
      snapshotResult = () async => mediaSnapshot;
      await tester.pumpWidget(const XmasButtonApp());
      await tester.pumpAndSettle();

      final rows = tester.widgetList<ListTile>(find.byType(ListTile)).toList();
      expect(rows, hasLength(2));
      expect(rows.map((row) => row.selected), [false, true]);
      expect(
        tester
            .getSemantics(find.byType(ListTile).at(1))
            .flagsCollection
            .isSelected,
        Tristate.isTrue,
      );

      await tester.ensureVisible(find.byType(ListTile).first);
      await tester.tap(find.byType(ListTile).first);
      await tester.pumpAndSettle();
      expect((mediaCommands.single.arguments as Map)['index'], 0);
      expect(
        tester
            .widgetList<ListTile>(find.byType(ListTile))
            .map((row) => row.selected),
        [true, false],
      );
    });

    testWidgets('renders and selects the sole bundled track', (tester) async {
      mediaSnapshot = {
        ...mediaSnapshot,
        'catalog': [
          {'index': 0, 'title': 'Jingle Bells'},
        ],
        'status': 'Ready',
        'transportAvailable': true,
        'playerPhase': 'PREPARED',
      };
      snapshotResult = () async => mediaSnapshot;
      await tester.pumpWidget(const XmasButtonApp());
      await tester.pumpAndSettle();

      final onlyTrackRow = find.byType(ListTile);
      expect(tester.widgetList<ListTile>(onlyTrackRow), hasLength(1));
      await tester.ensureVisible(onlyTrackRow.first);
      await tester.tap(onlyTrackRow.first);
      await tester.pumpAndSettle();
      expect((mediaCommands.single.arguments as Map)['index'], 0);
      expect(
        tester.getSemantics(onlyTrackRow.first).flagsCollection.isSelected,
        Tristate.isTrue,
      );
    });

    testWidgets(
      'keeps Play disabled during preparation and permits a failed-track retry',
      (tester) async {
        mediaSnapshot = {
          ...mediaSnapshot,
          'status': 'Ready',
          'detail': 'Button connected',
          'transportAvailable': true,
          'playerPhase': 'PREPARING',
          'trackError': null,
        };
        snapshotResult = () async => mediaSnapshot;
        await tester.pumpWidget(const XmasButtonApp());
        await tester.pump();

        final play = tester.widget<FilledButton>(find.byType(FilledButton));
        expect(play.onPressed, isNull);
        expect(find.byType(LinearProgressIndicator), findsOneWidget);

        await _emitState({
          ...mediaSnapshot,
          'playerPhase': 'IDLE',
          'trackError': 'Decoder rejected the bundled file',
        });
        await tester.pump();
        expect(
          tester.widget<FilledButton>(find.byType(FilledButton)).onPressed,
          isNotNull,
        );
        expect(
          find.text(
            'Could not play Jingle Bells. Tap Play to prepare this song again.',
          ),
          findsOneWidget,
        );
        expect(find.text('Decoder rejected the bundled file'), findsOneWidget);

        playAvailable = false;
        playAccepted = false;
        await tester.ensureVisible(find.text('Play'));
        await tester.tap(find.text('Play'));
        await tester.pump();
        await tester.pump();
        expect(find.text('Close and reopen Xmas Button.'), findsOneWidget);
      },
    );

    testWidgets('shows BLE detail with a separate setup retry', (tester) async {
      mediaSnapshot = {
        ...mediaSnapshot,
        'status': 'Error',
        'detail': 'Button disconnected',
        'transportAvailable': false,
      };
      snapshotResult = () async => mediaSnapshot;
      await tester.pumpWidget(const XmasButtonApp());
      await tester.pumpAndSettle();

      expect(find.text('Button disconnected'), findsOneWidget);
      expect(find.text('Tap Retry setup to try again.'), findsOneWidget);
      expect(find.text('Retry setup'), findsOneWidget);
      expect(find.textContaining('Tap Play to prepare'), findsNothing);
      expect(find.text('Close and reopen Xmas Button.'), findsNothing);
    });

    testWidgets(
      'wraps long native details and keeps readiness visible while the list scrolls',
      (tester) async {
        tester.view.physicalSize = const Size(320, 480);
        tester.view.devicePixelRatio = 1;
        addTearDown(tester.view.resetPhysicalSize);
        addTearDown(tester.view.resetDevicePixelRatio);
        final longTitle = 'Deck the Halls ' * 12;
        final longDetail = 'A detailed native player failure ' * 8;
        mediaSnapshot = {
          ...mediaSnapshot,
          'catalog': [
            {'index': 0, 'title': longTitle},
            {'index': 1, 'title': 'Jingle Bells'},
          ],
          'trackIndex': 0,
          'status': 'Ready',
          'detail': 'Button connected · ${'status detail ' * 8}',
          'transportAvailable': true,
          'playerPhase': 'IDLE',
          'trackError': longDetail,
        };
        snapshotResult = () async => mediaSnapshot;
        await tester.pumpWidget(const XmasButtonApp());
        await tester.pumpAndSettle();

        expect(find.text('Xmas Button'), findsOneWidget);
        expect(find.text('Ready'), findsOneWidget);
        expect(find.textContaining(longTitle.trim()), findsWidgets);
        expect(find.textContaining(longDetail.trim()), findsOneWidget);
        await tester.drag(find.byType(Scrollable).last, const Offset(0, -900));
        await tester.pumpAndSettle();

        expect(find.text('Xmas Button'), findsOneWidget);
        expect(find.text('Ready'), findsOneWidget);
        expect(
          tester.getRect(find.text('Ready')).top,
          greaterThanOrEqualTo(tester.getRect(find.byType(AppBar)).bottom),
        );
        expect(tester.takeException(), isNull);
        expect(find.byType(Scrollable), findsOneWidget);
      },
    );
  });
}

Future<void> _emitState(Map<String, dynamic> state) async {
  final messenger =
      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger;
  await messenger.handlePlatformMessage(
    _readiness.name,
    _readiness.codec.encodeMethodCall(MethodCall('stateChanged', state)),
    null,
  );
}
