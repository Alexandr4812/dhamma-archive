package com.example.buddhaqualities

data class Row(
    val no: String,
    val pali: String,
    val rus: String,
    val mean: String,
    val note: String
)

data class Table(
    val title: String,
    val source: String,
    val rows: List<Row>
)

/** Один раздел шпаргалок. Добавляется в Sheets.kt */
data class Sheet(
    val id: String,
    val title: String,
    val subtitle: String,
    val tag: String,
    val accent: Int,
    val formula: String,
    val tables: List<Table>,
    val notes: List<String>
)