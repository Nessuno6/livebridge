import 'dart:async';

import 'package:flutter/material.dart';

import '../../theme/livebridge_tokens.dart';
import 'lb_icon.dart';

OverlayEntry? _activeToastEntry;

void showLbToast(
  BuildContext context, {
  required String message,
  LbIconSymbol? icon,
  Duration duration = const Duration(milliseconds: 1800),
}) {
  _activeToastEntry?.remove();
  _activeToastEntry = null;

  final OverlayState overlay = Overlay.of(context, rootOverlay: true);

  late final OverlayEntry entry;
  entry = OverlayEntry(
    builder: (BuildContext overlayContext) {
      return _LbToastOverlay(
        message: message,
        icon: icon,
        duration: duration,
        onClosed: () {
          if (entry.mounted) {
            entry.remove();
          }
          if (_activeToastEntry == entry) {
            _activeToastEntry = null;
          }
        },
      );
    },
  );

  _activeToastEntry = entry;
  overlay.insert(entry);
}

class _LbToastOverlay extends StatefulWidget {
  const _LbToastOverlay({
    required this.message,
    required this.duration,
    required this.onClosed,
    this.icon,
  });

  final String message;
  final LbIconSymbol? icon;
  final Duration duration;
  final VoidCallback onClosed;

  @override
  State<_LbToastOverlay> createState() => _LbToastOverlayState();
}

class _LbToastOverlayState extends State<_LbToastOverlay> {
  bool _visible = false;
  Timer? _hideTimer;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted) {
        return;
      }
      setState(() => _visible = true);
      _hideTimer = Timer(widget.duration, _dismiss);
    });
  }

  @override
  void dispose() {
    _hideTimer?.cancel();
    super.dispose();
  }

  void _dismiss() {
    if (!mounted) {
      widget.onClosed();
      return;
    }
    setState(() => _visible = false);
    Timer(const Duration(milliseconds: 180), widget.onClosed);
  }

  @override
  Widget build(BuildContext context) {
    final LbPalette palette = LbPalette.of(context);
    final bool isLight = Theme.of(context).brightness == Brightness.light;
    final Color toastBg = isLight
        ? const Color(0xF23A3A3D)
        : const Color(0xF24D4D52);
    const Color toastFg = Color(0xFFFCFCFF);
    final double bottomInset = MediaQuery.paddingOf(context).bottom;

    return IgnorePointer(
      child: Material(
        color: Colors.transparent,
        child: Align(
          alignment: Alignment.bottomCenter,
          child: Padding(
            padding: EdgeInsets.fromLTRB(
              LbSpacing.screenHorizontal,
              0,
              LbSpacing.screenHorizontal,
              bottomInset + 80,
            ),
            child: AnimatedSlide(
              offset: _visible ? Offset.zero : const Offset(0, 0.18),
              duration: const Duration(milliseconds: 220),
              curve: LbMotion.defaultCurve,
              child: AnimatedOpacity(
                opacity: _visible ? 1 : 0,
                duration: const Duration(milliseconds: 200),
                curve: LbMotion.defaultCurve,
                child: ConstrainedBox(
                  constraints: const BoxConstraints(maxWidth: 420),
                  child: DecoratedBox(
                    decoration: ShapeDecoration(
                      color: toastBg,
                      shape: const StadiumBorder(),
                      shadows: isLight
                          ? <BoxShadow>[
                              BoxShadow(
                                color: Colors.black.withValues(alpha: 0.16),
                                blurRadius: 12,
                                offset: const Offset(0, 4),
                              ),
                            ]
                          : const <BoxShadow>[],
                    ),
                    child: Padding(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 20,
                        vertical: 12,
                      ),
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: <Widget>[
                          if (widget.icon != null) ...<Widget>[
                            LbIcon(
                              symbol: widget.icon!,
                              size: 18,
                              color: palette.accent,
                            ),
                            const SizedBox(width: LbSpacing.sm),
                          ],
                          Flexible(
                            child: Text(
                              widget.message,
                              style: LbTextStyles.body.copyWith(
                                color: toastFg,
                              ),
                            ),
                          ),
                        ],
                      ),
                    ),
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
