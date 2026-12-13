import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import io.github.samuolis.pill.PillMinimizeMotion
import io.github.samuolis.pill.animatePillMinimizeProgress
import io.github.samuolis.pill.PillBarDefaults
import io.github.samuolis.pill.PillNavigationBar
import io.github.samuolis.pill.PillNavigationItem

@Composable
fun Consumer(selected: String, onSelect: (String) -> Unit) {
    PillNavigationBar(
        items = listOf(PillNavigationItem("home", "Home", icon = { BasicText("H") })),
        selectedKey = selected,
        onSelect = onSelect,
        style = PillBarDefaults.glass(),
    )
}

@Composable
fun customBarWidth(minimized: Boolean) =
    PillMinimizeMotion(animatePillMinimizeProgress(minimized)).scaled(360.dp)
