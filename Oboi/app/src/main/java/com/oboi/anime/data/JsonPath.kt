package com.oboi.anime.data

import org.json.JSONArray
import org.json.JSONObject

class ApiRuleFormatException(message: String) : Exception(message)

/** Kazumi 规则使用的受限 JSONPath：$、.key、[n]、[*]、['key']、["key"] */
object RestrictedJsonPath {
    private sealed interface Step {
        data class Key(val key: String) : Step
        data class Index(val index: Int) : Step
        object Wildcard : Step
    }

    private val keyRegex = Regex("[A-Za-z0-9_$-]")

    fun validate(expression: String) {
        parse(expression)
    }

    fun read(document: Any?, expression: String): List<Any?> {
        val steps = parse(expression)
        var current: List<Any?> = listOf(document)
        for (step in steps) {
            val next = ArrayList<Any?>()
            when (step) {
                is Step.Key -> for (node in current) {
                    if (node is JSONObject && node.has(step.key) && !node.isNull(step.key)) {
                        next.add(node.opt(step.key))
                    }
                }
                is Step.Index -> for (node in current) {
                    if (node is JSONArray && step.index in 0 until node.length()) {
                        val v = node.opt(step.index)
                        if (v != null && v != JSONObject.NULL) next.add(v)
                    }
                }
                Step.Wildcard -> for (node in current) {
                    when (node) {
                        is JSONArray -> for (i in 0 until node.length()) {
                            val v = node.opt(i)
                            if (v != null && v != JSONObject.NULL) next.add(v)
                        }
                        is JSONObject -> for (key in node.keys()) {
                            val v = node.opt(key)
                            if (v != null && v != JSONObject.NULL) next.add(v)
                        }
                    }
                }
            }
            current = next
            if (current.isEmpty()) break
        }
        return current
    }

    fun readFirst(document: Any?, expression: String): Any? {
        val values = read(document, expression)
        return values.firstOrNull()
    }

    private fun parse(expression: String): List<Step> {
        if (expression.isEmpty() || !expression.startsWith("$")) {
            throw ApiRuleFormatException("JSONPath 必须以 \$ 开头: $expression")
        }
        val steps = ArrayList<Step>()
        var index = 1
        while (index < expression.length) {
            val char = expression[index]
            if (char == '.') {
                index++
                val start = index
                while (index < expression.length && keyRegex.matches(expression[index].toString())) index++
                if (index == start) throw ApiRuleFormatException("不支持的 JSONPath: $expression")
                steps.add(Step.Key(expression.substring(start, index)))
                continue
            }
            if (char == '[') {
                val end = findBracketEnd(expression, index)
                val content = expression.substring(index + 1, end).trim()
                when {
                    content == "*" -> steps.add(Step.Wildcard)
                    content.matches(Regex("\\d+")) -> steps.add(Step.Index(content.toInt()))
                    content.length >= 2 && ((content.startsWith("'") && content.endsWith("'")) ||
                        (content.startsWith("\"") && content.endsWith("\""))) -> {
                        steps.add(Step.Key(content.substring(1, content.length - 1)))
                    }
                    else -> throw ApiRuleFormatException("不支持的 JSONPath 片段: [$content]")
                }
                index = end + 1
                continue
            }
            throw ApiRuleFormatException("不支持的 JSONPath: $expression")
        }
        return steps
    }

    private fun findBracketEnd(expression: String, start: Int): Int {
        var quote: Char? = null
        var escaped = false
        for (i in start + 1 until expression.length) {
            val char = expression[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (char == '\\') {
                escaped = true
                continue
            }
            if (quote != null) {
                if (char == quote) quote = null
                continue
            }
            if (char == '\'' || char == '"') {
                quote = char
                continue
            }
            if (char == ']') return i
        }
        throw ApiRuleFormatException("JSONPath 缺少 ]: $expression")
    }
}
