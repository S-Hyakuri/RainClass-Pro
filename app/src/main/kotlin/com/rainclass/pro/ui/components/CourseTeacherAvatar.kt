package com.rainclass.pro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.rainclass.pro.core.model.Course

/**
 * Resolves a crisp academic subject glyph (`.tile` in Apple Scheme A) when no teacher photo exists,
 * falling back cleanly to a stable subject/teacher abbreviation.
 */
internal fun resolveCourseAcademicGlyph(courseName: String, teacher: String): String {
    val n = courseName.trim().lowercase()
    return when {
        n.contains("微积分") || n.contains("高等数学") || n.contains("工科数学") || n.contains("数学分析") -> "∫"
        n.contains("线性代数") || n.contains("矩阵") -> "A⁻¹"
        n.contains("物理") || n.contains("电磁") || n.contains("光学") || n.contains("力学") -> "λ"
        n.contains("概率") || n.contains("统计") || n.contains("随机") -> "σ"
        n.contains("离散") || n.contains("逻辑") -> "∀"
        n.contains("复变") -> "ℂ"
        n.contains("数据结构") || n.contains("算法") -> "O(n)"
        n.contains("电路") || n.contains("信号") || n.contains("模电") || n.contains("数电") -> "Ω"
        n.contains("化学") || n.contains("材料") -> "H₂"
        n.contains("英语") || n.contains("english") -> "Aa"
        else -> {
            val cleaned = teacher.trim()
            when {
                cleaned.isNotEmpty() && cleaned != "授课教师" -> cleaned.first().toString()
                courseName.isNotBlank() -> courseName.trim().first().toString()
                else -> "课"
            }
        }
    }
}

/**
 * Leading 41x43dp rounded tile matching `.tile` in Apple Scheme A:
 * prefers real teacher portrait via Coil 3 when available, otherwise displays a refined
 * italic serif academic symbol or stable monogram in soft-accent blue.
 */
@Composable
fun CourseTeacherAvatar(
    course: Course,
    sizeDp: Int = 42,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = ContinuousRoundedCornerShape(12.dp)
    val glyph = remember(course.name, course.teacher) {
        resolveCourseAcademicGlyph(course.name, course.teacher)
    }
    val widthDp = if (sizeDp == 42) 41.dp else sizeDp.dp
    val heightDp = if (sizeDp == 42) 43.dp else sizeDp.dp

    Box(
        modifier = modifier
            .size(width = widthDp, height = heightDp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = glyph,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.SemiBold,
                fontSize = when {
                    glyph.length >= 4 -> 13.sp
                    glyph.length >= 2 -> 16.sp
                    else -> 20.sp
                },
            ),
            color = accent,
            maxLines = 1,
            softWrap = false,
        )

        if (course.teacherAvatarUrl.isNotBlank()) {
            val context = LocalContext.current
            val request = remember(course.teacherAvatarUrl) {
                ImageRequest.Builder(context)
                    .data(course.teacherAvatarUrl)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = "${course.teacher} 头像",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape),
            )
        }
    }
}
