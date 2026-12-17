// Copyright 2024 Google LLC
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//      http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.
package com.google.android.libraries.places.compose.demo.presentation.landmark

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.google.android.libraries.places.compose.demo.R
import com.google.android.libraries.places.compose.demo.ui.theme.AndroidPlacesComposeDemoTheme

internal const val LANDMARK_PIN_ZOOM_THRESHOLD = 17f

/**
 * Returns `true` when [NearbyLandmarksMap] should render standard pins instead of custom pill labels.
 */
internal fun shouldRenderLandmarkPins(zoom: Float): Boolean = zoom < LANDMARK_PIN_ZOOM_THRESHOLD

/**
 * Renders a speech-bubble landmark marker pill showing [label] with configurable colors.
 */
// TODO: better outline for the landmark marker
@Composable
fun LandmarkMarker(
    label: String,
    textColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    borderColor: Color = MaterialTheme.colorScheme.primary,
    backgroundColor: Color = MaterialTheme.colorScheme.secondaryContainer,
) {
    val dipSize = 16.dp
    val dipHeight = 12.dp
    val cornerRadius = 14.dp
    val density = LocalDensity.current

    val borderShape = GenericShape { size, _ ->
        with(density) {
            reset()

            addRoundRect(
                roundRect = androidx.compose.ui.geometry.RoundRect(
                    rect = Rect(
                        offset = Offset(x = 0f, y = 0f),
                        size = Size(width = size.width, height = size.height),
                    ),
                    topLeft = CornerRadius(cornerRadius.toPx()),
                    topRight = CornerRadius(cornerRadius.toPx()),
                    bottomRight = CornerRadius(cornerRadius.toPx()),
                    bottomLeft = CornerRadius(cornerRadius.toPx()),
                ),
            )

            moveTo(size.width / 2f, size.height + dipHeight.toPx())
            lineTo(size.width / 2f + (dipSize.toPx() / 2), size.height)
            lineTo(size.width / 2f - (dipSize.toPx() / 2), size.height)
        }
    }

    Row(
        modifier = Modifier
            .padding(bottom = 12.dp)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = borderShape,
            )
            .background(
                color = backgroundColor,
                shape = borderShape,
            )
            .padding(
                top = 2.dp,
                bottom = 2.dp,
                end = 6.dp,
                start = 2.dp,
            ),
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(
                    shape = CircleShape,
                    color = borderColor,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                modifier = Modifier.size(16.dp),
                painter = painterResource(id = R.drawable.outline_pin_drop_24),
                contentDescription = null,
                tint = backgroundColor,
            )
        }
        Text(
            modifier = Modifier.padding(start = 4.dp),
            text = label,
            color = textColor,
        )
    }
}

@Preview(showBackground = true)
@Composable
fun LandmarkMarkerPreview() {
    AndroidPlacesComposeDemoTheme {
        LandmarkMarker(label = "Landmark")
    }
}

@Preview(showBackground = true)
@Composable
fun LandmarkMarkerSelectedPreview() {
    AndroidPlacesComposeDemoTheme {
        LandmarkMarker(
            label = "Landmark",
            textColor = MaterialTheme.colorScheme.onSecondaryContainer,
            borderColor = MaterialTheme.colorScheme.onSecondaryContainer,
            backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
        )
    }
}
