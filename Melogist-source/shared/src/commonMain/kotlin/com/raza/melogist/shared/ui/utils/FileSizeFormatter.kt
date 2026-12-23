package com.raza.melogist.shared.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.raza.melogist.shared.generated.resources.Res
import com.raza.melogist.shared.generated.resources.file_size_unit_byte
import com.raza.melogist.shared.generated.resources.file_size_unit_gigabyte
import com.raza.melogist.shared.generated.resources.file_size_unit_kilobyte
import com.raza.melogist.shared.generated.resources.file_size_unit_megabyte
import com.raza.melogist.shared.generated.resources.file_size_unit_terabyte
import com.raza.melogist.shared.utils.FileSizeUnits
import com.raza.melogist.shared.utils.formatFileSize
import org.jetbrains.compose.resources.stringResource

@Composable
fun rememberFileSizeFormatter(): (Long) -> String {
    val units =
        FileSizeUnits(
            byte = stringResource(Res.string.file_size_unit_byte),
            kilobyte = stringResource(Res.string.file_size_unit_kilobyte),
            megabyte = stringResource(Res.string.file_size_unit_megabyte),
            gigabyte = stringResource(Res.string.file_size_unit_gigabyte),
            terabyte = stringResource(Res.string.file_size_unit_terabyte),
        )
    return remember(units) { { bytes -> formatFileSize(bytes, units) } }
}
