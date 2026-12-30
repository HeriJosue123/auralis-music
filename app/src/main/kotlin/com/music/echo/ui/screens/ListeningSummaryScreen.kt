package com.music.echo.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.music.echo.ui.components.ExpressiveBarChart
import com.music.echo.viewmodels.DayUsageData
import com.music.echo.viewmodels.ListeningSummaryViewModel
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.component.EchoSwitch
import echo.music.iad1tya.ui.component.IconButton
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListeningSummaryScreen(
  navController: NavController,
  viewModel: ListeningSummaryViewModel = hiltViewModel(),
) {
  val weekTotalMs by viewModel.weekTotalMs.collectAsState()
  val weekDailyData by viewModel.weekDailyData.collectAsState()
  val vibeSummary by viewModel.vibeSummary.collectAsState()
  val weekOffset by viewModel.weekOffset.collectAsState()

  var showDailyBreakdown by remember { mutableStateOf(true) }

  fun formatMs(ms: Long): String {
    val totalMinutes = ms / 60000
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
  }

  val weekLabel = if (weekOffset == 0) "Esta semana" else "Hace ${weekOffset} sem."

  var showDatePicker by remember { mutableStateOf(false) }

  // Hoist the state outside the conditional so switching to "year picker" mode doesn't destroy the
  // state
  val datePickerState = rememberDatePickerState()

  if (showDatePicker) {
    LaunchedEffect(Unit) {
      val initial =
        LocalDate.now()
          .minusWeeks(weekOffset.toLong())
          .atStartOfDay()
          .toInstant(ZoneOffset.UTC)
          .toEpochMilli()
      datePickerState.selectedDateMillis = initial
    }

    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            datePickerState.selectedDateMillis?.let { viewModel.setWeekFromEpoch(it) }
            showDatePicker = false
          },
        ) {
          Text("OK")
        }
      },
      dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") } },
    ) {
      DatePicker(state = datePickerState, showModeToggle = false)
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(text = "Resumen de escucha") },
        navigationIcon = {
          IconButton(onClick = { navController.navigateUp() }) {
            Icon(painter = painterResource(id = R.drawable.arrow_back), contentDescription = "Atrás")
          }
        },
      )
    },
  ) { paddingValues ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(paddingValues).padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        if (vibeSummary.dominantVibePlayTime > 0 || vibeSummary.dominantVibe == "✨ Variado") {
          Card(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            colors =
              CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
              ),
            shape = RoundedCornerShape(16.dp),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Text(
                text = "Tu estilo musical de la semana",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(text = "¡${vibeSummary.dominantVibe} es tu estilo más escuchado esta semana!")

              val direction = if (vibeSummary.percentageChange >= 0) "aumentó" else "bajó"
              if (vibeSummary.previousVibePlayTime > 0) {
                Text(
                  text =
                    "Tu escucha de ${vibeSummary.dominantVibe.split(" ")[1]} $direction un ${kotlin.math.abs(vibeSummary.percentageChange)}% respecto a la semana pasada.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
              } else {
                Text(
                  text = "¡Descubriste este estilo esta semana!",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
              }
            }
          }
        }
      }
      item { Spacer(modifier = Modifier.height(8.dp)) }

      // Usage Card
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            ),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Top,
            ) {
              Column {
                Text(
                  text = "Total escuchado",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = formatMs(weekTotalMs),
                  style = MaterialTheme.typography.headlineLarge,
                  fontWeight = FontWeight.Normal,
                )
              }
              androidx.compose.material3.IconButton(onClick = { showDatePicker = true }) {
                Icon(
                  painter = painterResource(id = R.drawable.ic_calendar_month),
                  contentDescription = "Elegir fecha",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Spacer(modifier = Modifier.height(16.dp))

            ExpressiveBarChart(
              days =
                weekDailyData.ifEmpty {
                  listOf(
                      "Lunes",
                      "Martes",
                      "Miércoles",
                      "Jueves",
                      "Viernes",
                      "Sábado",
                      "Domingo",
                    )
                    .map { DayUsageData(it, 0L, 0L, 0L, 0L, 0L) }
                },
              todayIndex =
                if (viewModel.weekOffset.value == 0) java.time.LocalDate.now().dayOfWeek.value - 1
                else -1,
              onDayClick = { timestamp: Long ->
                if (timestamp > 0L) {
                  navController.navigate("detailed_listening_history/$timestamp")
                }
              },
              modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Week navigation pill
            OutlinedCard(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(50),
              border =
                androidx.compose.foundation.BorderStroke(
                  1.dp,
                  MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                ),
              colors =
                CardDefaults.outlinedCardColors(
                  containerColor = androidx.compose.ui.graphics.Color.Transparent,
                ),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                IconButton(onClick = { viewModel.goToPreviousWeek() }) {
                  Icon(
                    painter = painterResource(id = R.drawable.ic_nav_chevron_left),
                    contentDescription = "Semana anterior",
                    modifier = Modifier.size(16.dp),
                  )
                }
                Text(
                  text = weekLabel,
                  style = MaterialTheme.typography.bodyLarge,
                  fontWeight = FontWeight.Medium,
                )
                IconButton(onClick = { viewModel.goToNextWeek() }) {
                  Icon(
                    painter = painterResource(id = R.drawable.ic_nav_chevron_right),
                    contentDescription = "Semana siguiente",
                    modifier = Modifier.size(16.dp),
                    tint =
                      if (viewModel.isCurrentWeek())
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                      else MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }
        }
      }

      // Show daily breakdown toggle
      item {
        val containerColor by
          animateColorAsState(
            targetValue =
              if (showDailyBreakdown) {
                MaterialTheme.colorScheme.primaryContainer
              } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
              },
            label = "containerColor",
          )
        val contentColor =
          if (showDailyBreakdown) MaterialTheme.colorScheme.onPrimaryContainer
          else MaterialTheme.colorScheme.onSurfaceVariant

        Card(
          onClick = { showDailyBreakdown = !showDailyBreakdown },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(50),
          colors = CardDefaults.cardColors(containerColor = containerColor),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Detalle de escucha",
              style = MaterialTheme.typography.titleMedium,
              color = contentColor,
            )
            EchoSwitch(checked = showDailyBreakdown, onCheckedChange = { showDailyBreakdown = it })
          }
        }
      }

      // Days Usage Breakdown - always visible (not gated by toggle here)
      item {
        val days =
          if (weekDailyData.isNotEmpty()) {
            weekDailyData
          } else {
            listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")
              .map { name -> DayUsageData(name, 0L, 0L, 0L, 0L, 0L) }
          }

        val expandedStates = remember(days.size) { days.map { mutableStateOf(false) } }

        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          days.forEachIndexed { index, dayData ->
            val isFirst = index == 0
            val isLast = index == days.size - 1
            val isExpanded = expandedStates[index].value
            val prevExpanded = if (index > 0) expandedStates[index - 1].value else false

            val topRadius by
              animateDpAsState(
                targetValue = if (isFirst || prevExpanded) 16.dp else 2.dp,
                label = "topRadius_$index",
              )
            val bottomRadius by
              animateDpAsState(
                targetValue = if (isExpanded || isLast) 16.dp else 2.dp,
                label = "bottomRadius_$index",
              )
            val cardShape =
              RoundedCornerShape(
                topStart = topRadius,
                topEnd = topRadius,
                bottomStart = bottomRadius,
                bottomEnd = bottomRadius,
              )

            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = cardShape,
              onClick = { expandedStates[index].value = !expandedStates[index].value },
              colors =
                CardDefaults.cardColors(
                  containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                ),
            ) {
              Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(text = dayData.dayName, style = MaterialTheme.typography.bodyLarge)
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text(
                      text = formatMs(dayData.totalMs),
                      style = MaterialTheme.typography.bodyLarge,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                      painter =
                        painterResource(
                          id = if (isExpanded) R.drawable.expand_less else R.drawable.expand_more,
                        ),
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }

                AnimatedVisibility(
                  visible = isExpanded,
                  enter = expandVertically() + fadeIn(),
                  exit = shrinkVertically() + fadeOut(),
                ) {
                  val breakdownItems =
                    listOf(
                      "Canciones" to formatMs(dayData.songsMs),
                      "Artistas" to formatMs(dayData.artistsMs),
                      "Álbumes" to formatMs(dayData.albumsMs),
                    )
                  Column(
                    modifier =
                      Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    breakdownItems.forEachIndexed { i, (label, value) ->
                      val subShape =
                        when (i) {
                          0 ->
                            RoundedCornerShape(
                              topStart = 12.dp,
                              topEnd = 12.dp,
                              bottomStart = 2.dp,
                              bottomEnd = 2.dp,
                            )
                          breakdownItems.size - 1 ->
                            RoundedCornerShape(
                              topStart = 2.dp,
                              topEnd = 2.dp,
                              bottomStart = 12.dp,
                              bottomEnd = 12.dp,
                            )
                          else -> RoundedCornerShape(2.dp)
                        }
                      Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = subShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        tonalElevation = 0.dp,
                      ) {
                        Row(
                          modifier =
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                          horizontalArrangement = Arrangement.SpaceBetween,
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                          Text(
                            text = value,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(60.dp)) }
    }
  }
}
