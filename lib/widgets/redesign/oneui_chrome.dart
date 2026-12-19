import 'dart:ui';

import 'package:flutter/material.dart';

import '../../theme/livebridge_tokens.dart';

/// One UI 9 press-recoil wrapper: 100ms linear press -> 350ms decelerate release.
class OneUiRecoil extends StatefulWidget {
  const OneUiRecoil({
    super.key,
    required this.child,
    this.onTap,
    this.pressedScale = LbMotion.recoilCardScale,
  });

  final Widget child;
  final VoidCallback? onTap;
  final double pressedScale;

  @override
  State<OneUiRecoil> createState() => _OneUiRecoilState();
}

class _OneUiRecoilState extends State<OneUiRecoil> {
  bool _pressed = false;

  @override
  Widget build(BuildContext context) {
    final bool interactive = widget.onTap != null;
    return GestureDetector(
      behavior: HitTestBehavior.opaque,
      onTap: widget.onTap,
      onTapDown: interactive ? (_) => setState(() => _pressed = true) : null,
      onTapUp: interactive ? (_) => setState(() => _pressed = false) : null,
      onTapCancel: interactive ? () => setState(() => _pressed = false) : null,
      child: AnimatedScale(
        scale: _pressed && interactive ? widget.pressedScale : 1.0,
        duration: _pressed
            ? LbMotion.recoilPressDuration
            : LbMotion.recoilReleaseDuration,
        curve: _pressed ? Curves.linear : LbMotion.defaultCurve,
        child: widget.child,
      ),
    );
  }
}

/// One UI 9 progressive edge veil: fades content smoothly into background at top/bottom.
class OneUiEdgeVeil extends StatelessWidget {
  const OneUiEdgeVeil.top({
    super.key,
    required this.height,
  }) : _isTop = true;

  const OneUiEdgeVeil.bottom({
    super.key,
    required this.height,
  }) : _isTop = false;

  final double height;
  final bool _isTop;

  @override
  Widget build(BuildContext context) {
    final Color bg = LbPalette.of(context).background;
    return IgnorePointer(
      child: SizedBox(
        width: double.infinity,
        height: height,
        child: DecoratedBox(
          decoration: BoxDecoration(
            gradient: LinearGradient(
              begin: _isTop ? Alignment.topCenter : Alignment.bottomCenter,
              end: _isTop ? Alignment.bottomCenter : Alignment.topCenter,
              stops: const <double>[0.0, 0.42, 1.0],
              colors: <Color>[
                bg,
                bg.withValues(alpha: 0.86),
                bg.withValues(alpha: 0.0),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

/// One UI 9 floating glass pill container (blur 24dp, 80% tint, 1px rim, light-only shadow).
class OneUiGlassPill extends StatelessWidget {
  const OneUiGlassPill({
    super.key,
    required this.child,
    this.height = LbSpacing.topActionPillHeight,
    this.padding = const EdgeInsets.symmetric(horizontal: 4),
  });

  final Widget child;
  final double height;
  final EdgeInsetsGeometry padding;

  @override
  Widget build(BuildContext context) {
    final LbPalette palette = LbPalette.of(context);
    final bool isLight = Theme.of(context).brightness == Brightness.light;

    return Container(
      height: height,
      decoration: ShapeDecoration(
        shape: const StadiumBorder(),
        shadows: isLight
            ? <BoxShadow>[
                BoxShadow(
                  color: palette.shadowOuter,
                  offset: const Offset(0, 4),
                  blurRadius: 12,
                ),
              ]
            : const <BoxShadow>[],
      ),
      child: ClipPath(
        clipper: const ShapeBorderClipper(shape: StadiumBorder()),
        child: BackdropFilter(
          filter: ImageFilter.blur(
            sigmaX: LbSpacing.bottomNavBlur,
            sigmaY: LbSpacing.bottomNavBlur,
          ),
          child: Container(
            padding: padding,
            decoration: ShapeDecoration(
              color: palette.navBlurTint,
              shape: StadiumBorder(
                side: BorderSide(color: palette.navBorder, width: 1),
              ),
            ),
            child: child,
          ),
        ),
      ),
    );
  }
}
