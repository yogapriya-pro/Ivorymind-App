package com.example.parentmode

data class EvaluationResult(
    val accuracy: Double,
    val precision: Double,
    val recall: Double,
    val f1Score: Double,
    val tp: Int,
    val tn: Int,
    val fp: Int,
    val fn: Int
)

object EvaluationMetrics {

    fun evaluate(actual: List<Int>, predicted: List<Int>): EvaluationResult {

        var tp = 0
        var tn = 0
        var fp = 0
        var fn = 0

        for (i in actual.indices) {

            if (actual[i] == 1 && predicted[i] == 1) tp++
            else if (actual[i] == 0 && predicted[i] == 0) tn++
            else if (actual[i] == 0 && predicted[i] == 1) fp++
            else if (actual[i] == 1 && predicted[i] == 0) fn++
        }

        val accuracy = (tp + tn).toDouble() / (tp + tn + fp + fn)

        val precision = if ((tp + fp) == 0) 0.0 else tp.toDouble() / (tp + fp)

        val recall = if ((tp + fn) == 0) 0.0 else tp.toDouble() / (tp + fn)

        val f1 = if (precision + recall == 0.0) 0.0
        else 2 * (precision * recall) / (precision + recall)

        return EvaluationResult(
            accuracy, precision, recall, f1, tp, tn, fp, fn
        )
    }
}