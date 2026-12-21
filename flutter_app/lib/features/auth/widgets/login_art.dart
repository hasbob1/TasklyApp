import 'dart:math' as math;

import 'package:flutter/material.dart';

import '../../../core/theme.dart';

class IslamicPattern extends StatelessWidget {
  const IslamicPattern({super.key});

  @override
  Widget build(BuildContext context) =>
      IgnorePointer(child: CustomPaint(painter: _PatternPainter(Colors.white.withValues(alpha: 0.07))));
}

class _PatternPainter extends CustomPainter {
  const _PatternPainter(this.color);
  final Color color;

  @override
  void paint(Canvas canvas, Size size) {
    const cell = 72.0;
    final paint = Paint()
      ..color = color
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1;
    var row = 0;
    for (var y = 0.0; y < size.height + cell; y += cell, row++) {
      final shift = row.isEven ? 0.0 : cell / 2;
      for (var x = -cell + shift; x < size.width + cell; x += cell) {
        canvas.drawPath(_star(Offset(x, y), cell * 0.38, cell * 0.29), paint);
      }
    }
  }

  Path _star(Offset c, double outer, double inner) {
    final path = Path();
    for (var i = 0; i < 16; i++) {
      final radius = i.isEven ? outer : inner;
      final angle = -math.pi / 2 + i * math.pi / 8;
      final p = c + Offset(math.cos(angle), math.sin(angle)) * radius;
      i == 0 ? path.moveTo(p.dx, p.dy) : path.lineTo(p.dx, p.dy);
    }
    return path..close();
  }

  @override
  bool shouldRepaint(_PatternPainter old) => old.color != color;
}

class NoorLogo extends StatelessWidget {
  const NoorLogo({super.key, this.size = 112});
  final double size;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        color: Colors.white.withValues(alpha: 0.10),
        border: Border.all(color: Colors.white.withValues(alpha: 0.25), width: 1.5),
        boxShadow: [BoxShadow(color: kGold.withValues(alpha: 0.28), blurRadius: 40, spreadRadius: 4)],
      ),
      child: Center(child: CustomPaint(size: Size.square(size * 0.48), painter: const _CrescentPainter(kGold))),
    );
  }
}

class _CrescentPainter extends CustomPainter {
  const _CrescentPainter(this.color);
  final Color color;

  @override
  void paint(Canvas canvas, Size size) {
    final r = size.shortestSide / 2;
    final c = size.center(Offset.zero);
    final moon = Path()..addOval(Rect.fromCircle(center: c, radius: r));
    final cut = Path()..addOval(Rect.fromCircle(center: c.translate(r * 0.45, -r * 0.18), radius: r * 0.82));
    final paint = Paint()..color = color;
    canvas.drawPath(Path.combine(PathOperation.difference, moon, cut), paint);

    final star = Path();
    final sc = c.translate(r * 0.45, -r * 0.18);
    for (var i = 0; i < 10; i++) {
      final radius = i.isEven ? r * 0.26 : r * 0.11;
      final angle = -math.pi / 2 + i * math.pi / 5;
      final p = sc + Offset(math.cos(angle), math.sin(angle)) * radius;
      i == 0 ? star.moveTo(p.dx, p.dy) : star.lineTo(p.dx, p.dy);
    }
    canvas.drawPath(star..close(), paint);
  }

  @override
  bool shouldRepaint(_CrescentPainter old) => old.color != color;
}

class GoogleMark extends StatelessWidget {
  const GoogleMark({super.key, this.size = 18});
  final double size;

  @override
  Widget build(BuildContext context) => CustomPaint(size: Size.square(size), painter: const _GooglePainter());
}

class _GooglePainter extends CustomPainter {
  const _GooglePainter();

  @override
  void paint(Canvas canvas, Size size) {
    final s = size.width;
    final stroke = s * 0.2;
    final c = Offset(s / 2, s / 2);
    final rect = Rect.fromCircle(center: c, radius: (s - stroke) / 2);
    Paint arc(Color color) => Paint()
      ..color = color
      ..style = PaintingStyle.stroke
      ..strokeWidth = stroke;
    const d = math.pi / 180;
    const blue = Color(0xFF4285F4);
    canvas.drawArc(rect, 225 * d, 90 * d, false, arc(const Color(0xFFEA4335)));
    canvas.drawArc(rect, 135 * d, 90 * d, false, arc(const Color(0xFFFBBC05)));
    canvas.drawArc(rect, 45 * d, 90 * d, false, arc(const Color(0xFF34A853)));
    canvas.drawArc(rect, 0, 45 * d, false, arc(blue));
    canvas.drawRect(Rect.fromLTRB(c.dx, c.dy - stroke / 2, s, c.dy + stroke / 2), Paint()..color = blue);
  }

  @override
  bool shouldRepaint(_GooglePainter old) => false;
}
