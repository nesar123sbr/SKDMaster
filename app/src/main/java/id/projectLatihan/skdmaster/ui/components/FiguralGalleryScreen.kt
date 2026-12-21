package id.projectLatihan.skdmaster.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.core.SeededRandomProvider
import id.projectLatihan.skdmaster.core.StableSeed
import id.projectLatihan.skdmaster.domain.engine.figural.FiguralAnalogyGenerator
import id.projectLatihan.skdmaster.domain.engine.figural.FiguralMatrixGenerator
import id.projectLatihan.skdmaster.domain.engine.figural.FiguralSerialGenerator
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.ui.theme.LocalSemanticColors
import kotlinx.serialization.json.Json

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FiguralGalleryScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var seedIndex by remember { mutableIntStateOf(1) }
    val semantic = LocalSemanticColors.current

    val samples = remember(seedIndex) {
        val rng = SeededRandomProvider()
        val json = Json { ignoreUnknownKeys = true }
        val serial = FiguralSerialGenerator(rng, json)
        val analogy = FiguralAnalogyGenerator(rng, json)
        val matrix = FiguralMatrixGenerator(rng, json)

        listOfNotNull(
            serial.generate(
                RawQuestionJson("dbg-ser-1", "GENERATOR", "TIU", "FIGURAL_SERIAL", generator = "figural.serial"),
                StableSeed.questionSeed("dbg-ser-1", "gallery", seedIndex),
            ),
            analogy.generate(
                RawQuestionJson("dbg-ana-1", "GENERATOR", "TIU", "FIGURAL_ANALOGI", generator = "figural.analogy"),
                StableSeed.questionSeed("dbg-ana-1", "gallery", seedIndex),
            ),
            matrix.generate(
                RawQuestionJson("dbg-mat-1", "GENERATOR", "TIU", "FIGURAL_MATRIKS", generator = "figural.matrix"),
                StableSeed.questionSeed("dbg-mat-1", "gallery", seedIndex),
            ),
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.figural_gallery_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { seedIndex++ }) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.figural_gallery_resample),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.figural_gallery_seed_fmt, seedIndex),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            items(samples, key = { it.questionId }) { q ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = q.subCategory.displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        q.figurePromptJson?.let { FiguralPromptView(promptJson = it) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            q.options.forEachIndexed { idx, opt ->
                                val letter = ('A' + idx).toString()
                                val isAnswer = opt.score == 5
                                Card(
                                    modifier = Modifier.weight(1f),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isAnswer) {
                                            semantic.successContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                    ),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        opt.figureJson?.let { FigureFromJsonTile(figureJson = it, size = 48.dp) }
                                        Text(
                                            text = if (isAnswer) "$letter ★" else letter,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = q.explanation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
