import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

const cafeGreen = Color(0xFF05552C);
const cafeDark = Color(0xFF06231A);
const cafeCream = Color(0xFFF3F2E3);

final cafeTheme = ThemeData(
  useMaterial3: true,
  colorScheme: ColorScheme.fromSeed(seedColor: cafeGreen, primary: cafeGreen),
  scaffoldBackgroundColor: cafeCream,
  appBarTheme: const AppBarTheme(backgroundColor: cafeCream, foregroundColor: cafeGreen),
  cardTheme: const CardThemeData(color: Colors.white, elevation: 0),
);

String money(num value) => '${NumberFormat('#,##0.00', 'en_US').format(value)} MAD';
