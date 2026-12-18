package com.github.chsxthwik.gochat.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.chsxthwik.gochat.data.AgentPhase
import com.github.chsxthwik.gochat.data.AgentStep
import com.github.chsxthwik.gochat.data.AgentStepStatus
import com.github.chsxthwik.gochat.data.AgentTask
import com.github.chsxthwik.gochat.data.AgentTaskStatus
import com.github.chsxthwik.gochat.ui.theme.GoColors
import com.github.chsxthwik.gochat.ui.theme.GoShape
import com.github.chsxthwik.gochat.ui.theme.GoType

private val PHASES = listOf(
    AgentPhase.UNDERSTAND.name, AgentPhase.PLAN.name, AgentPhase.ACT.name,
    AgentPhase.VERIFY.name, AgentPhase.REPORT.name,
)

/** One line saying what the run is doing right now, in plain words. */
private fun statusLine(task: AgentTask, steps: List<AgentStep>): String = when (task.status) {
    AgentTaskStatus.AWAITING_APPROVAL.name -> "Plan ready for review"
    AgentTaskStatus.FAILED.name -> "Run failed"
    AgentTaskStatus.INTERRUPTED.name -> "Run interrupted"
    AgentTaskStatus.CANCELLED.name -> "Stopped"
    AgentTaskStatus.DONE.name -> "Done"
    else -> when (task.phase) {
        AgentPhase.UNDERSTAND.name -> "Reading the request"
        AgentPhase.PLAN.name -> "Planning"
        AgentPhase.ACT.name -> {
            val cur = steps.indexOfFirst { it.status == AgentStepStatus.RUNNING.name }
            if (cur >= 0 && steps.isNotEmpty()) "Step ${cur + 1} of ${steps.size}" else "Working"
        }
        AgentPhase.VERIFY.name -> "Checking the result"
        else -> "Writing the answer"
    }
}

/**
 * Agent run card: status line and phase progress on top, the plan and its
 * steps below, and the approval or resume action when the run needs the user.
 */
@Composable
fun AgentTimeline(
    task: AgentTask,
    steps: List<AgentStep>,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
) {
    val live = task.status == AgentTaskStatus.RUNNING.name || task.status == AgentTaskStatus.AWAITING_APPROVAL.name
    val failed = task.status == AgentTaskStatus.FAILED.name
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(GoShape.L))
            .background(GoColors.Surface)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Checklist, null,
                tint = if (failed) GoColors.Error else GoColors.Accent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Agent", style = GoType.Caption)
                Text(
                    statusLine(task, steps),
                    style = GoType.Label.copy(color = if (failed) GoColors.Error else GoColors.Text),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (live) {
                TextButton(onClick = onCancel) { Text("Stop", color = GoColors.TextDim) }
            } else {
                Spacer(Modifier.height(40.dp))
            }
        }

        Spacer(Modifier.height(10.dp))
        PhaseBar(task, Modifier.padding(end = 8.dp))

        if (task.planSummary.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(task.planSummary, style = GoType.BodySmall.copy(color = GoColors.Text, fontSize = 14.sp, lineHeight = 20.sp), modifier = Modifier.padding(end = 8.dp))
        }

        if (steps.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(Modifier.padding(end = 8.dp)) { steps.forEach { s -> StepRow(s) } }
        }

        when (task.status) {
            AgentTaskStatus.AWAITING_APPROVAL.name -> {
                Spacer(Modifier.height(14.dp))
                Row(Modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onApprove,
                        shape = RoundedCornerShape(GoShape.S),
                        colors = ButtonDefaults.buttonColors(containerColor = GoColors.Accent, contentColor = GoColors.OnAccent),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    ) { Text("Run plan", style = GoType.Label.copy(color = GoColors.OnAccent)) }
                    Button(
                        onClick = onReject,
                        shape = RoundedCornerShape(GoShape.S),
                        colors = ButtonDefaults.buttonColors(containerColor = GoColors.SurfaceHigh, contentColor = GoColors.Text),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    ) { Text("Answer directly", style = GoType.Label) }
                }
            }
            AgentTaskStatus.INTERRUPTED.name, AgentTaskStatus.FAILED.name -> {
                if (task.error.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(task.error, style = GoType.BodySmall.copy(color = GoColors.Error), maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 8.dp))
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onResume,
                    shape = RoundedCornerShape(GoShape.S),
                    colors = ButtonDefaults.buttonColors(containerColor = GoColors.SurfaceHigh, contentColor = GoColors.Text),
                    contentPadding = PaddingValues(start = 14.dp, end = 18.dp, top = 10.dp, bottom = 10.dp),
                ) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Resume run", style = GoType.Label)
                }
            }
        }
    }
}

/** Five equal segments, one per phase: done, current, failed, or still to come. */
@Composable
private fun PhaseBar(task: AgentTask, modifier: Modifier = Modifier) {
    val cur = PHASES.indexOf(task.phase)
    Row(modifier.fillMaxWidth().height(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        PHASES.forEachIndexed { i, _ ->
            val color = when {
                task.status == AgentTaskStatus.DONE.name -> GoColors.Accent.copy(alpha = 0.55f)
                task.status == AgentTaskStatus.FAILED.name && i == cur -> GoColors.Error
                i < cur -> GoColors.Accent.copy(alpha = 0.55f)
                i == cur -> GoColors.Accent
                else -> GoColors.SurfaceTop
            }
            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(color))
        }
    }
}

/** Collapsed strip for a finished run; tap to see its steps. */
@Composable
fun RunSummary(task: AgentTask, stepCount: Int, expanded: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(GoShape.Pill))
            .background(GoColors.Surface)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { contentDescription = if (expanded) "Hide agent steps" else "Show agent steps" }
            .padding(start = 12.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Checklist, null, tint = GoColors.Accent, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            buildString {
                append("Agent ran $stepCount ${if (stepCount == 1) "step" else "steps"}")
                val wall = task.updatedAt - task.createdAt
                if (wall > 0) append(" in %.0fs".format(wall / 1000f))
            },
            style = GoType.CaptionStrong.copy(fontSize = 13.sp),
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            null, tint = GoColors.TextFaint, modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun StepRow(s: AgentStep) {
    val detail = when {
        s.status == AgentStepStatus.DONE.name && s.output.isNotBlank() -> s.output
        s.status == AgentStepStatus.FAILED.name && s.error.isNotBlank() -> s.error
        else -> ""
    }
    var open by remember { mutableStateOf(false) }
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(GoShape.Xs))
                .then(if (detail.isNotBlank()) Modifier.clickable(role = Role.Button, onClickLabel = if (open) "Hide output" else "Show output") { open = !open } else Modifier)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(Modifier.padding(top = 2.dp).size(16.dp), contentAlignment = Alignment.Center) {
                when (s.status) {
                    AgentStepStatus.DONE.name ->
                        Icon(Icons.Default.CheckCircle, "Done", tint = GoColors.Accent, modifier = Modifier.size(16.dp))
                    AgentStepStatus.RUNNING.name ->
                        CircularProgressIndicator(Modifier.size(13.dp), strokeWidth = 1.5.dp, color = GoColors.Accent, trackColor = GoColors.SurfaceTop)
                    AgentStepStatus.FAILED.name ->
                        Icon(Icons.Default.Cancel, "Failed", tint = GoColors.Error, modifier = Modifier.size(16.dp))
                    else ->
                        Box(Modifier.size(12.dp).border(1.5.dp, GoColors.LineStrong, CircleShape))
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                s.title,
                style = GoType.BodySmall.copy(
                    fontSize = 14.sp, lineHeight = 20.sp,
                    color = when (s.status) {
                        AgentStepStatus.RUNNING.name -> GoColors.Text
                        AgentStepStatus.FAILED.name -> GoColors.Error
                        AgentStepStatus.DONE.name -> GoColors.TextDim
                        else -> GoColors.TextFaint
                    },
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            val dur = if (s.startedAt > 0 && s.finishedAt > 0) s.finishedAt - s.startedAt else 0
            if (dur > 0) {
                Spacer(Modifier.width(8.dp))
                Text("%.1fs".format(dur / 1000f), style = GoType.Caption, modifier = Modifier.padding(top = 2.dp))
            }
            if (detail.isNotBlank()) {
                Icon(
                    if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    null, tint = GoColors.TextFaint, modifier = Modifier.padding(start = 4.dp, top = 1.dp).size(18.dp),
                )
            }
        }
        if (open && detail.isNotBlank()) {
            Text(
                detail,
                style = GoType.MonoDim,
                maxLines = 14,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 26.dp, top = 2.dp, bottom = 6.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(GoShape.S))
                    .background(GoColors.CodeBg)
                    .padding(10.dp),
            )
        }
    }
}
