package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.VehicleType

private val CommercialPlateYellow = Color(0xFFFFD54F)
private val PrivatePlateWhite = Color(0xFFFFFFFF)
private val PlateBorderBlack = Color(0xFF1A1C19)
private val IndStripBlue = Color(0xFF0D47A1)

@Composable
fun IndianNumberPlateBadge(
  vehicleNumber: String,
  vehicleType: VehicleType = VehicleType.AUTO,
  modifier: Modifier = Modifier,
) {
  val isCommercial = vehicleType != VehicleType.BIKE
  val plateBg = if (isCommercial) CommercialPlateYellow else PrivatePlateWhite

  Surface(
    shape = RoundedCornerShape(6.dp),
    color = plateBg,
    border = BorderStroke(1.5.dp, PlateBorderBlack),
    shadowElevation = 1.dp,
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier =
          Modifier
            .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp))
            .background(IndStripBlue)
            .padding(horizontal = 5.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "IND",
          color = Color.White,
          fontSize = 8.sp,
          fontWeight = FontWeight.ExtraBold,
          letterSpacing = 0.5.sp,
        )
      }
      Text(
        text = vehicleNumber.trim().uppercase().ifBlank { "—" },
        color = PlateBorderBlack,
        style = MaterialTheme.typography.labelLarge,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.6.sp,
        modifier = Modifier.padding(end = 8.dp, top = 2.dp, bottom = 2.dp),
      )
    }
  }
}
