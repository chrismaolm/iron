package com.example.assistant

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.FitnessRepository
import com.example.data.MealItem
import com.example.data.MealType
import com.example.data.UserGoals
import com.example.data.WeightItem
import com.example.data.WorkoutCategory
import com.example.data.WorkoutItem
import com.example.data.dateKeyDaysAgo
import com.example.data.todayDateKey
import java.util.UUID

/**
 * IronPulse host adapter implementing the reusable AssistantConfig contract.
 * Keeps all fitness business rules cleanly isolated from the core assistant package.
 */
object IronPulseAssistantAdapter {

    private fun stepMinutesFor(steps: Int): Int =
        (steps / 100).coerceAtLeast(if (steps > 0) 1 else 0)

    private fun stepCaloriesFor(steps: Int): Int =
        (steps * 0.04).toInt()

    fun createConfig(
        context: Context,
        repository: FitnessRepository,
        llmClient: OpenAiCompatibleAssistantClient? = null,
        getCurrentWorkouts: () -> List<WorkoutItem>,
        getCurrentMeals: () -> List<MealItem>,
        getCurrentWeights: () -> List<WeightItem>,
        getCurrentGoals: () -> UserGoals,
        isCloudSyncActive: () -> Boolean,
        onNavigateTab: (String) -> Unit,
    ): AssistantConfig {
        val appMeta = AssistantAppMeta(
            appName = "IronPulse 燃铁",
            assistantName = "燃铁助手",
            subtitle = "卡路里计算 · 时长统计 · 数据查询 · 训练建议",
            domainPrompt = "你是专业健身数据与营养助手，核心职责为：" +
                "1) 计算摄入卡路里及蛋白质/碳水/脂肪；" +
                "2) 计算训练与步数消耗卡路里；" +
                "3) 统计每日/近7天/近30天/近90天锻炼时长与分类占比；" +
                "4) 计算热量差、完成率、体重变化、营养供能比、BMR/TDEE 等指标；" +
                "5) 查找历史训练、饮食和体重记录；" +
                "6) 结合实时数据给出具体可执行的训练、饮食与恢复建议。" +
                "数据必须优先引用实时上下文和工具结果，若某条记录热量为空则如实说明暂未估算出数据，绝不编造虚假数值。",
            starterPrompts = listOf(
                "计算我今天的摄入和消耗卡路里",
                "统计我本周的锻炼时长",
                "估算一碗牛肉面和一颗鸡蛋的热量",
                "计算我的热量差与三大营养素占比",
                "查找我最近做过的力量训练",
                "根据我的数据给出今天的饮食和训练建议",
            ),
        )

        val manifest = listOf(
            AssistantCapability(
                id = "calculate_intake_calories",
                name = "计算摄入卡路里",
                hint = "汇总指定日期饮食总摄入，或估算指定食物的热量与蛋白/碳水/脂肪",
                aliases = listOf("摄入", "卡路里", "热量", "吃了", "食物", "营养", "蛋白质", "碳水", "脂肪", "intake", "meal"),
                paramExample = "计算今天摄入卡路里，或估算鸡胸肉沙拉的热量",
                scope = AssistantToolScope.IN_APP,
                actionType = ToolActionType.READ,
            ),
            AssistantCapability(
                id = "calculate_burned_calories",
                name = "计算消耗卡路里",
                hint = "汇总指定日期已完成训练与今日步数消耗，或估算某项运动消耗",
                aliases = listOf("消耗", "燃脂", "烧了", "卡路里", "运动消耗", "步数消耗", "burn", "calorie"),
                paramExample = "计算今天消耗了多少卡路里",
                scope = AssistantToolScope.IN_APP,
                actionType = ToolActionType.READ,
            ),
            AssistantCapability(
                id = "get_workout_duration_stats",
                name = "统计锻炼时长",
                hint = "统计今日/7天/30天/90天总锻炼时长，含分类时长与步数折算时长",
                aliases = listOf("时长", "时间", "练了多久", "锻炼时长", "运动时长", "统计时长", "duration", "time"),
                paramExample = "统计我近 7 天的锻炼时长",
                scope = AssistantToolScope.IN_APP,
                actionType = ToolActionType.READ,
            ),
            AssistantCapability(
                id = "calculate_fitness_metrics",
                name = "计算数据指标",
                hint = "计算热量差、完成率、体重变化、宏量供能比及基础代谢估算",
                aliases = listOf("计算", "热量差", "缺口", "占比", "完成率", "平均值", "变化", "BMI", "BMR", "TDEE", "metrics"),
                paramExample = "计算我的热量差与三大营养素占比",
                scope = AssistantToolScope.IN_APP,
                actionType = ToolActionType.READ,
            ),
            AssistantCapability(
                id = "search_fitness_data",
                name = "查找数据记录",
                hint = "按关键词、日期或类别查找训练、饮食与体重历史记录",
                aliases = listOf("查找", "查询", "搜索", "历史", "记录", "找一下", "search", "find", "list"),
                paramExample = "查找包含「深蹲」或「鸡胸」的记录",
                scope = AssistantToolScope.IN_APP,
                actionType = ToolActionType.READ,
            ),
            AssistantCapability(
                id = "get_today_summary",
                name = "今日概览与建议",
                hint = "汇总今日摄入、消耗、时长、步数与最新体重，作为建议依据",
                aliases = listOf("建议", "总结", "概览", "今日", "指导", "分析", "summary", "advice"),
                paramExample = "总结我今天的进度并给出建议",
                scope = AssistantToolScope.IN_APP,
                actionType = ToolActionType.READ,
            ),
            AssistantCapability(
                id = "get_stats_overview",
                name = "周期趋势统计",
                hint = "汇总 7 天 / 30 天 / 90 天训练频次、消耗、摄入、时长与体重变化",
                aliases = listOf("统计", "周报", "趋势", "7天", "30天", "90天", "stats", "trend"),
                paramExample = "查看近 7 天或 30 天的数据统计",
                scope = AssistantToolScope.IN_APP,
                actionType = ToolActionType.READ,
            ),
            AssistantCapability(
                id = "list_workouts",
                name = "查看训练清单",
                hint = "按日期查看力量、有氧、HIIT、拉伸计划与完成状态",
                aliases = listOf("训练", "运动", "列表", "workout"),
                paramExample = "列出今天的训练清单",
                scope = AssistantToolScope.IN_APP,
                actionType = ToolActionType.READ,
            ),
            AssistantCapability(
                id = "list_meals",
                name = "查看饮食清单",
                hint = "按日期查看每餐食物、热量与蛋白质/碳水/脂肪",
                aliases = listOf("饮食", "餐食", "菜单", "meal"),
                paramExample = "看看我今天记录了哪些食物",
                scope = AssistantToolScope.IN_APP,
                actionType = ToolActionType.READ,
            ),
            AssistantCapability(
                id = "web_search_fitness",
                name = "联网知识检索",
                hint = "只读检索公开运动营养、热量参考与训练恢复建议并附来源",
                aliases = listOf("联网", "科普", "查资料", "web"),
                paramExample = "联网检索高蛋白低脂食谱",
                scope = AssistantToolScope.WEB,
                actionType = ToolActionType.WEB_SEARCH,
            ),
            AssistantCapability(
                id = "navigate_tab",
                name = "切换应用页面",
                hint = "跳转到训练(home)、饮食(fuel)、数据(stats)或设置(profile)",
                aliases = listOf("打开", "跳转", "页面", "navigate"),
                paramExample = "打开我的数据统计页",
                scope = AssistantToolScope.IN_APP,
                actionType = ToolActionType.NAVIGATE,
            ),
        )

        val handlers = object : AssistantHandlers {
            override fun buildLiveContextSnapshot(): String {
                val today = todayDateKey()
                val goals = getCurrentGoals()
                val todayWorkouts = getCurrentWorkouts().filter { it.dateKey == today }
                val completed = todayWorkouts.filter { it.completed }
                val stepMin = stepMinutesFor(goals.todaySteps)
                val stepKcal = stepCaloriesFor(goals.todaySteps)
                val workoutBurn = completed.sumOf { it.caloriesBurned ?: 0 }
                val missingBurnCount = completed.count { it.caloriesBurned == null }
                val burnedTotal = workoutBurn + stepKcal
                val durationTotal = completed.sumOf { it.durationMinutes } + stepMin

                val todayMeals = getCurrentMeals().filter { it.dateKey == today }
                val intakeTotal = todayMeals.sumOf { it.calories ?: 0 }
                val missingMealCount = todayMeals.count { it.calories == null }
                val protein = todayMeals.sumOf { it.proteinGrams ?: 0 }
                val carbs = todayMeals.sumOf { it.carbsGrams ?: 0 }
                val fat = todayMeals.sumOf { it.fatGrams ?: 0 }
                val latestWeight = getCurrentWeights().maxByOrNull { it.dateKey }

                return buildString {
                    appendLine("日期：$today")
                    appendLine("今日训练：已完成 ${completed.size}/${todayWorkouts.size} 项（另含今日步数 ${goals.todaySteps} 步）")
                    appendLine("今日消耗：${burnedTotal}kcal（训练 ${workoutBurn}kcal + 步数估算 ${stepKcal}kcal）/ 目标 ${goals.dailyCalorieBurnGoal}kcal" +
                        if (missingBurnCount > 0) "（另有 $missingBurnCount 项完成训练暂无热量数据）" else "")
                    appendLine("今日锻炼时长：${durationTotal} 分钟（训练 ${completed.sumOf { it.durationMinutes }} 分钟 + 步数折算 $stepMin 分钟）")
                    appendLine("今日摄入：${intakeTotal}kcal / 目标 ${goals.dailyCalorieIntakeGoal}kcal · 蛋白 ${protein}g / 碳水 ${carbs}g / 脂肪 ${fat}g" +
                        if (missingMealCount > 0) "（另有 $missingMealCount 餐暂无热量数据）" else "")
                    appendLine("今日热量差（摄入-消耗）：${intakeTotal - burnedTotal}kcal")
                    if (latestWeight != null) {
                        val bfText = latestWeight.bodyFatPercent?.let { "，体脂 ${String.format("%.1f", it)}%" }.orEmpty()
                        appendLine("最新体重：${String.format("%.1f", latestWeight.weightKg)}kg$bfText (${latestWeight.dateKey})，目标体重 ${String.format("%.1f", goals.targetWeightKg)}kg")
                    }
                    if (todayWorkouts.isNotEmpty()) {
                        appendLine("今日训练清单：" + todayWorkouts.joinToString("、") {
                            val cal = it.caloriesBurned?.let { c -> "${c}kcal" } ?: "热量空"
                            "${it.title}(${if (it.completed) "已完成" else "待办"},${it.durationMinutes}分,$cal)"
                        })
                    }
                }
            }

            override suspend fun executeTool(
                call: ParsedToolCall,
                capability: AssistantCapability,
            ): ToolExecutionResult {
                val today = todayDateKey()
                val goals = getCurrentGoals()
                return when (call.name) {
                    "calculate_intake_calories" -> {
                        val mealName = call.params["food"] ?: call.params["mealName"] ?: call.params["name"]
                        if (!mealName.isNullOrBlank() && llmClient != null) {
                            val mealTypeLabel = call.params["mealType"] ?: "餐食"
                            val estResult = NutritionCalorieEstimator.estimateMealNutrition(
                                client = llmClient,
                                mealName = mealName.trim(),
                                mealTypeLabel = mealTypeLabel,
                            )
                            return estResult.fold(
                                onSuccess = { est ->
                                    val text = "食物「${mealName.trim()}」估算：\n" +
                                        "- 热量：${est.calories} kcal\n" +
                                        "- 蛋白质：${est.proteinGrams} g\n" +
                                        "- 碳水：${est.carbsGrams} g\n" +
                                        "- 脂肪：${est.fatGrams} g"
                                    ToolExecutionResult(call.id, call.name, true, "已估算「${mealName.trim()}」热量：${est.calories}kcal", text)
                                },
                                onFailure = {
                                    ToolExecutionResult(call.id, call.name, false, "助手暂时无法估算该食物热量，请检查大模型设置。")
                                },
                            )
                        }
                        val date = call.params["dateKey"] ?: today
                        val list = getCurrentMeals().filter { it.dateKey == date }
                        val missing = list.count { it.calories == null }
                        val total = list.sumOf { it.calories ?: 0 }
                        val protein = list.sumOf { it.proteinGrams ?: 0 }
                        val carbs = list.sumOf { it.carbsGrams ?: 0 }
                        val fat = list.sumOf { it.fatGrams ?: 0 }
                        val detail = buildString {
                            appendLine("日期：$date")
                            appendLine("记录餐数：${list.size} 餐（其中 $missing 餐暂无估算数据）")
                            appendLine("累计摄入：${total} kcal / 目标 ${goals.dailyCalorieIntakeGoal} kcal")
                            appendLine("三大营养素：蛋白质 ${protein}g · 碳水 ${carbs}g · 脂肪 ${fat}g")
                            list.forEach { m ->
                                val c = m.calories?.let { "${it}kcal" } ?: "—"
                                appendLine("- ${m.name} (${m.mealType.name}): $c")
                            }
                        }
                        ToolExecutionResult(call.id, call.name, true, "$date 摄入 ${total} kcal", detail)
                    }

                    "calculate_burned_calories" -> {
                        val title = call.params["title"] ?: call.params["activity"]
                        val dur = call.params["durationMinutes"]?.toIntOrNull()
                        if (!title.isNullOrBlank() && dur != null && dur > 0 && llmClient != null) {
                            val tempWorkout = WorkoutItem(
                                id = "tmp",
                                title = title.trim(),
                                category = WorkoutCategory.fromRaw(call.params["category"]?.uppercase()),
                                durationMinutes = dur.coerceIn(1, 600),
                                caloriesBurned = null,
                                completed = false,
                                dateKey = today,
                                notes = call.params["notes"].orEmpty(),
                            )
                            val latestW = getCurrentWeights().maxByOrNull { it.dateKey }?.weightKg
                            val estResult = NutritionCalorieEstimator.estimateWorkoutCalories(llmClient, tempWorkout, latestW)
                            return estResult.fold(
                                onSuccess = { kcal ->
                                    ToolExecutionResult(
                                        call.id,
                                        call.name,
                                        true,
                                        "「${title.trim()}」(${dur}分钟) 预计消耗 ${kcal} kcal",
                                        "活动：${title.trim()}\n时长：${dur} 分钟\n估算消耗：${kcal} kcal",
                                    )
                                },
                                onFailure = {
                                    ToolExecutionResult(call.id, call.name, false, "助手暂时无法估算该运动消耗，请检查大模型设置。")
                                },
                            )
                        }
                        val date = call.params["dateKey"] ?: today
                        val completed = getCurrentWorkouts().filter { it.dateKey == date && it.completed }
                        val workoutBurn = completed.sumOf { it.caloriesBurned ?: 0 }
                        val missing = completed.count { it.caloriesBurned == null }
                        val stepKcal = if (date == today) stepCaloriesFor(goals.todaySteps) else 0
                        val total = workoutBurn + stepKcal
                        val detail = buildString {
                            appendLine("日期：$date")
                            appendLine("总消耗：${total} kcal / 目标 ${goals.dailyCalorieBurnGoal} kcal")
                            appendLine("- 已完成训练消耗：${workoutBurn} kcal（${completed.size} 项，其中 $missing 项暂无数据）")
                            if (date == today) {
                                appendLine("- 今日步数折算（${goals.todaySteps}步）：${stepKcal} kcal")
                            }
                            completed.forEach { w ->
                                val c = w.caloriesBurned?.let { "${it}kcal" } ?: "—"
                                appendLine("  · ${w.title} (${w.durationMinutes}分): $c")
                            }
                        }
                        ToolExecutionResult(call.id, call.name, true, "$date 消耗 ${total} kcal", detail)
                    }

                    "get_workout_duration_stats" -> {
                        val days = when (call.params["range"]?.lowercase()) {
                            "today", "1d", "1" -> 1
                            "30d", "30", "month" -> 30
                            "90d", "90", "quarter" -> 90
                            else -> 7
                        }
                        val startKey = dateKeyDaysAgo((days - 1).toLong())
                        val completed = getCurrentWorkouts().filter { it.dateKey >= startKey && it.completed }
                        val stepMin = stepMinutesFor(goals.todaySteps)
                        val workoutMin = completed.sumOf { it.durationMinutes }
                        val totalMin = workoutMin + stepMin
                        val byCategory = completed.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { it.durationMinutes } }
                        val detail = buildString {
                            appendLine("统计周期：近 $days 天 ($startKey ~ $today)")
                            appendLine("累计锻炼时长：$totalMin 分钟（日均 ${String.format("%.1f", totalMin.toDouble() / days)} 分钟）")
                            appendLine("- 训练项目时长：$workoutMin 分钟（共 ${completed.size} 次）")
                            appendLine("- 今日步数折算：$stepMin 分钟（${goals.todaySteps} 步）")
                            if (byCategory.isNotEmpty()) {
                                appendLine("分类分布：" + byCategory.entries.joinToString(" · ") { "${it.key.name} ${it.value}分" })
                            }
                        }
                        ToolExecutionResult(call.id, call.name, true, "近 $days 天累计锻炼 $totalMin 分钟", detail)
                    }

                    "calculate_fitness_metrics" -> {
                        val days = when (call.params["range"]?.lowercase()) {
                            "30d", "30" -> 30
                            "90d", "90" -> 90
                            "7d", "7" -> 7
                            else -> 1
                        }
                        val startKey = dateKeyDaysAgo((days - 1).toLong())
                        val allW = getCurrentWorkouts().filter { it.dateKey >= startKey }
                        val completed = allW.filter { it.completed }
                        val meals = getCurrentMeals().filter { it.dateKey >= startKey }
                        val weights = getCurrentWeights().sortedBy { it.dateKey }
                        val latestWeight = weights.lastOrNull()?.weightKg

                        val stepKcal = stepCaloriesFor(goals.todaySteps)
                        val totalBurn = completed.sumOf { it.caloriesBurned ?: 0 } + stepKcal
                        val totalIntake = meals.sumOf { it.calories ?: 0 }
                        val net = totalIntake - totalBurn
                        val adherence = if (allW.isNotEmpty()) completed.size * 100 / allW.size else 0

                        val p = meals.sumOf { it.proteinGrams ?: 0 }
                        val c = meals.sumOf { it.carbsGrams ?: 0 }
                        val f = meals.sumOf { it.fatGrams ?: 0 }
                        val macroKcal = (p * 4 + c * 4 + f * 9).coerceAtLeast(1)

                        val heightCm = call.params["heightCm"]?.toDoubleOrNull()
                        val bmiLine = if (heightCm != null && heightCm in 100.0..240.0 && latestWeight != null) {
                            val m = heightCm / 100.0
                            "BMI：${String.format("%.1f", latestWeight / (m * m))}"
                        } else null

                        val periodWeights = weights.filter { it.dateKey >= startKey }
                        val delta = if (periodWeights.size >= 2) periodWeights.last().weightKg - periodWeights.first().weightKg else null

                        val detail = buildString {
                            appendLine("周期：近 $days 天 ($startKey ~ $today)")
                            appendLine("总摄入：${totalIntake} kcal | 总消耗：${totalBurn} kcal | 热量差：${if (net > 0) "+" else ""}$net kcal")
                            appendLine("日均摄入：${totalIntake / days} kcal | 日均消耗：${totalBurn / days} kcal")
                            appendLine("训练完成率：$adherence% (${completed.size}/${allW.size})")
                            if (p + c + f > 0) {
                                val pPct = p * 4 * 100 / macroKcal
                                val cPct = c * 4 * 100 / macroKcal
                                val fPct = f * 9 * 100 / macroKcal
                                appendLine("三大营养素供能比：蛋白质 $pPct% (${p}g) · 碳水 $cPct% (${c}g) · 脂肪 $fPct% (${f}g)")
                            }
                            if (delta != null) {
                                appendLine("周期体重变化：${if (delta >= 0) "+" else ""}${String.format("%.1f", delta)} kg")
                            }
                            if (latestWeight != null) {
                                appendLine("距目标体重（${String.format("%.1f", goals.targetWeightKg)}kg）：${String.format("%+.1f", latestWeight - goals.targetWeightKg)} kg")
                            }
                            if (bmiLine != null) appendLine(bmiLine)
                        }
                        ToolExecutionResult(call.id, call.name, true, "已完成近 $days 天核心数据计算", detail)
                    }

                    "search_fitness_data" -> {
                        val keyword = (call.params["keyword"] ?: call.params["query"] ?: call.params["q"] ?: "").trim()
                        val dateFilter = call.params["dateKey"]?.trim().takeIf { !it.isNullOrBlank() }
                        val ws = getCurrentWorkouts().filter { w ->
                            (dateFilter == null || w.dateKey == dateFilter) &&
                                (keyword.isBlank() || w.title.contains(keyword, ignoreCase = true) ||
                                    w.notes.contains(keyword, ignoreCase = true) ||
                                    w.category.name.contains(keyword, ignoreCase = true))
                        }.take(10)
                        val ms = getCurrentMeals().filter { m ->
                            (dateFilter == null || m.dateKey == dateFilter) &&
                                (keyword.isBlank() || m.name.contains(keyword, ignoreCase = true) ||
                                    m.mealType.name.contains(keyword, ignoreCase = true))
                        }.take(10)
                        val wts = getCurrentWeights().filter { wt ->
                            (dateFilter == null || wt.dateKey == dateFilter) &&
                                (keyword.isBlank() || wt.note.contains(keyword, ignoreCase = true) || "体重".contains(keyword))
                        }.sortedByDescending { it.dateKey }.take(8)

                        val detail = buildString {
                            if (ws.isEmpty() && ms.isEmpty() && wts.isEmpty()) {
                                append("未查找到匹配「$keyword」的数据。")
                            } else {
                                if (ws.isNotEmpty()) {
                                    appendLine("【训练记录 ${ws.size} 条】")
                                    ws.forEach { w ->
                                        val cal = w.caloriesBurned?.let { "${it}kcal" } ?: "—"
                                        appendLine("- ${w.dateKey} ${w.title} (${w.durationMinutes}分, $cal, ${if (w.completed) "已完成" else "待办"})")
                                    }
                                }
                                if (ms.isNotEmpty()) {
                                    appendLine("【饮食记录 ${ms.size} 条】")
                                    ms.forEach { m ->
                                        val cal = m.calories?.let { "${it}kcal" } ?: "—"
                                        appendLine("- ${m.dateKey} ${m.name} (${m.mealType.name}, $cal)")
                                    }
                                }
                                if (wts.isNotEmpty()) {
                                    appendLine("【体重记录 ${wts.size} 条】")
                                    wts.forEach { wt ->
                                        appendLine("- ${wt.dateKey} ${String.format("%.1f", wt.weightKg)}kg ${wt.note}")
                                    }
                                }
                            }
                        }
                        ToolExecutionResult(
                            call.id,
                            call.name,
                            true,
                            "查找到 ${ws.size} 条训练、${ms.size} 条饮食、${wts.size} 条体重",
                            detail,
                        )
                    }

                    "get_today_summary" -> ToolExecutionResult(
                        callId = call.id,
                        toolName = call.name,
                        success = true,
                        summary = "已获取今日训练与饮食汇总",
                        dataText = buildLiveContextSnapshot(),
                    )

                    "list_workouts" -> {
                        val date = call.params["dateKey"] ?: today
                        val list = getCurrentWorkouts().filter { it.dateKey == date }
                        val data = if (list.isEmpty()) "该日期暂无训练记录。"
                        else list.joinToString("\n") { w ->
                            val extra = buildString {
                                if (w.sets != null && w.reps != null) append(" ${w.sets}x${w.reps}")
                                if (w.weightKg != null) append(" @${w.weightKg}kg")
                                if (w.distanceKm != null) append(" ${w.distanceKm}km")
                            }
                            val calLabel = w.caloriesBurned?.let { "${it}kcal" } ?: "暂无"
                            "- [${if (w.completed) "已完成" else "待办"}] ${w.title} (${w.category.name}, ${w.durationMinutes}分, $calLabel$extra)"
                        }
                        ToolExecutionResult(call.id, call.name, true, "查询到 ${list.size} 条训练记录", data)
                    }

                    "list_meals" -> {
                        val date = call.params["dateKey"] ?: today
                        val list = getCurrentMeals().filter { it.dateKey == date }
                        val total = list.sumOf { it.calories ?: 0 }
                        val data = if (list.isEmpty()) "该日期暂无饮食记录。"
                        else list.joinToString("\n") { m ->
                            val cStr = m.calories?.let { "${it}kcal" } ?: "暂无"
                            val pStr = m.proteinGrams?.let { "${it}g" } ?: "-"
                            val cbStr = m.carbsGrams?.let { "${it}g" } ?: "-"
                            val fStr = m.fatGrams?.let { "${it}g" } ?: "-"
                            "- ${m.name} (${m.mealType.name}): $cStr · 蛋白$pStr / 碳水$cbStr / 脂肪$fStr"
                        } + "\n总摄入：${total}kcal"
                        ToolExecutionResult(call.id, call.name, true, "查询到 ${list.size} 条饮食记录（共 ${total}kcal）", data)
                    }

                    "get_stats_overview" -> {
                        val days = when (call.params["range"]?.lowercase()) {
                            "30d", "30" -> 30
                            "90d", "90" -> 90
                            else -> 7
                        }
                        val startKey = dateKeyDaysAgo((days - 1).toLong())
                        val ws = getCurrentWorkouts().filter { it.dateKey >= startKey && it.completed }
                        val ms = getCurrentMeals().filter { it.dateKey >= startKey }
                        val wts = getCurrentWeights().filter { it.dateKey >= startKey }.sortedBy { it.dateKey }
                        val totalBurn = ws.sumOf { it.caloriesBurned ?: 0 } + stepCaloriesFor(goals.todaySteps)
                        val totalIntake = ms.sumOf { it.calories ?: 0 }
                        val totalDur = ws.sumOf { it.durationMinutes } + stepMinutesFor(goals.todaySteps)
                        val totalDist = ws.sumOf { it.distanceKm ?: 0.0 }
                        val totalVol = ws.sumOf { it.strengthVolumeKg }
                        val delta = if (wts.size >= 2) wts.last().weightKg - wts.first().weightKg else null
                        val data = buildString {
                            appendLine("周期：近 $days 天 ($startKey ~ $today)")
                            appendLine("完成训练：${ws.size} 次，累计消耗 ${totalBurn}kcal（含今日步数），累计时长 ${totalDur} 分钟")
                            appendLine("累计摄入：${totalIntake}kcal，热量差：${totalIntake - totalBurn}kcal")
                            if (totalDist > 0.0) appendLine("累计距离：${String.format("%.1f", totalDist)} km")
                            if (totalVol > 0.0) appendLine("累计力量容量：${totalVol.toInt()} kg")
                            if (delta != null) appendLine("体重变化：${if (delta >= 0) "+" else ""}${String.format("%.1f", delta)} kg")
                        }
                        ToolExecutionResult(call.id, call.name, true, "已生成近 $days 天数据概览", data)
                    }

                    "navigate_tab" -> {
                        val raw = call.params["tab"]?.lowercase().orEmpty()
                        val target = when {
                            raw.contains("fuel") || raw.contains("diet") || raw.contains("饮食") -> "fuel"
                            raw.contains("stat") || raw.contains("数据") -> "stats"
                            raw.contains("prof") || raw.contains("me") || raw.contains("我的") || raw.contains("设置") -> "profile"
                            else -> "home"
                        }
                        onNavigateTab(target)
                        ToolExecutionResult(call.id, call.name, true, "已切换到「$target」页面")
                    }

                    else -> ToolExecutionResult(call.id, call.name, false, "暂不能完成：未实现的能力 ${call.name}")
                }
            }

            override suspend fun launchExternal(request: ExternalLaunchRequest): Result<String> {
                return runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(request.targetUri)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (intent.resolveActivity(context.packageManager) == null) {
                        throw IllegalStateException("设备上未安装可处理「${request.targetAppLabel}」的应用")
                    }
                    context.startActivity(intent)
                    "已打开 ${request.targetAppLabel}"
                }
            }

            override suspend fun webSearch(
                query: String,
                policy: AssistantWebPolicy,
            ): Result<Pair<String, List<SourceCitation>>> = PublicWebSearchClient.search(query, policy)
        }

        return AssistantConfig(
            appMeta = appMeta,
            manifest = manifest,
            handlers = handlers,
        )
    }
}
