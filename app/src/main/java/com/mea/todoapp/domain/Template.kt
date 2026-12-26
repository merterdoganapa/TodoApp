package com.mea.todoapp.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable

/** A task as it is written down in a template. Everything goes by name, because the original may be gone. */
@Serializable
data class TemplateTask(
    val title: String,
    val notes: String = "",
    val priority: Priority = Priority.NONE,
    val duration: Int? = null,
    val subtasks: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val section: String? = null,
    /** Days after the first one. Null for a task without a date. */
    val day: Int? = null,
    val minute: Int? = null,
    val reminders: List<Int> = emptyList(),
)

/** Tasks that are needed again and again, ready to be put on a list. */
data class Template(
    val id: Long = 0,
    val name: String,
    val emoji: String,
    val color: Int,
    /** In the order in which they stand on the list. */
    val sections: List<String> = emptyList(),
    val tasks: List<TemplateTask> = emptyList(),
) {
    val hasDates: Boolean get() = tasks.any { it.day != null }
    val minutes: Int get() = tasks.sumOf { it.duration ?: 0 }
}

/** Turns [tasks] into a template. Dates are kept as the distance to the earliest of them. */
fun templateOf(name: String, emoji: String, color: Int, tasks: List<Task>, sections: List<ListSection> = emptyList()): Template {
    val first = tasks.mapNotNull { it.dueDate }.minOrNull()
    val names = sections.associate { it.id to it.name }
    return Template(
        name = name,
        emoji = emoji,
        color = color,
        sections = sections.map { it.name },
        tasks = tasks.map { task ->
            TemplateTask(
                title = task.title,
                notes = task.notes,
                priority = task.priority,
                duration = task.durationMinutes,
                subtasks = task.subtasks.map { it.title },
                tags = task.tags.map { it.name },
                section = names[task.sectionId],
                day = task.dueDate?.let { ChronoUnit.DAYS.between(first, it).toInt() },
                minute = task.dueTime?.toMinuteOfDay(),
                reminders = task.reminders,
            )
        },
    )
}

/** The task that comes out of this when the template begins on [start]. Without a start there are no dates. */
fun TemplateTask.toTask(start: LocalDate?, list: TaskList?, section: ListSection?, tags: List<Tag>): Task {
    val date = day?.let { start?.plusDays(it.toLong()) }
    return Task(
        title = title,
        notes = notes,
        list = list,
        sectionId = section?.id,
        priority = priority,
        dueDate = date,
        dueTime = minute?.takeIf { date != null }?.let(::minuteOfDay),
        durationMinutes = duration,
        subtasks = subtasks.map { Subtask(title = it) },
        tags = tags,
        reminders = if (date == null) emptyList() else reminders,
    )
}

/**
 * Reads a template that ships with the app: its name, then "#section" or "task|minutes|day" per line.
 * Minutes and day may be missing.
 */
fun parseTemplate(lines: List<String>, emoji: String, color: Int): Template {
    val sections = mutableListOf<String>()
    val tasks = lines.drop(1).mapNotNull { line ->
        if (line.startsWith("#")) {
            sections += line.drop(1).trim()
            return@mapNotNull null
        }
        val parts = line.split('|')
        TemplateTask(
            title = parts[0].trim(),
            duration = parts.getOrNull(1)?.trim()?.toIntOrNull(),
            section = sections.lastOrNull(),
            day = parts.getOrNull(2)?.trim()?.toIntOrNull(),
        )
    }
    return Template(name = lines.first(), emoji = emoji, color = color, sections = sections, tasks = tasks)
}
