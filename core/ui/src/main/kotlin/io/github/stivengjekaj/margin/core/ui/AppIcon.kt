package io.github.stivengjekaj.margin.core.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.stivengjekaj.margin.core.theme.IconStyle

/** The semantic icons of the app. Each one has a vector for every built-in icon style. */
enum class AppIcon(
    private val outlined: () -> ImageVector,
    private val filled: () -> ImageVector,
    private val rounded: () -> ImageVector
) {
    Dashboard({ Icons.Outlined.Dashboard }, { Icons.Filled.Dashboard }, { Icons.Rounded.Dashboard }),
    Notes({ Icons.Outlined.Description }, { Icons.Filled.Description }, { Icons.Rounded.Description }),
    Calendar({ Icons.Outlined.CalendarMonth }, { Icons.Filled.CalendarMonth }, { Icons.Rounded.CalendarMonth }),
    Settings({ Icons.Outlined.Settings }, { Icons.Filled.Settings }, { Icons.Rounded.Settings }),
    Add({ Icons.Outlined.Add }, { Icons.Filled.Add }, { Icons.Rounded.Add }),
    Search({ Icons.Outlined.Search }, { Icons.Filled.Search }, { Icons.Rounded.Search }),
    Folder({ Icons.Outlined.Folder }, { Icons.Filled.Folder }, { Icons.Rounded.Folder }),
    FolderOpen({ Icons.Outlined.FolderOpen }, { Icons.Filled.FolderOpen }, { Icons.Rounded.FolderOpen }),
    Note({ Icons.Outlined.Article }, { Icons.Filled.Article }, { Icons.Rounded.Article }),
    Pin({ Icons.Outlined.PushPin }, { Icons.Filled.PushPin }, { Icons.Rounded.PushPin }),
    Delete({ Icons.Outlined.Delete }, { Icons.Filled.Delete }, { Icons.Rounded.Delete }),
    More({ Icons.Outlined.MoreVert }, { Icons.Filled.MoreVert }, { Icons.Rounded.MoreVert }),
    Back({ Icons.AutoMirrored.Outlined.ArrowBack }, { Icons.AutoMirrored.Filled.ArrowBack }, { Icons.AutoMirrored.Rounded.ArrowBack }),
    Check({ Icons.Outlined.Check }, { Icons.Filled.Check }, { Icons.Rounded.Check }),
    Close({ Icons.Outlined.Close }, { Icons.Filled.Close }, { Icons.Rounded.Close }),
    Edit({ Icons.Outlined.Edit }, { Icons.Filled.Edit }, { Icons.Rounded.Edit }),
    Alarm({ Icons.Outlined.Alarm }, { Icons.Filled.Alarm }, { Icons.Rounded.Alarm }),
    Undo({ Icons.Outlined.Undo }, { Icons.Filled.Undo }, { Icons.Rounded.Undo }),
    Redo({ Icons.Outlined.Redo }, { Icons.Filled.Redo }, { Icons.Rounded.Redo }),
    Bold({ Icons.Outlined.FormatBold }, { Icons.Filled.FormatBold }, { Icons.Rounded.FormatBold }),
    Italic({ Icons.Outlined.FormatItalic }, { Icons.Filled.FormatItalic }, { Icons.Rounded.FormatItalic }),
    BulletList({ Icons.Outlined.FormatListBulleted }, { Icons.Filled.FormatListBulleted }, { Icons.Rounded.FormatListBulleted }),
    NumberList({ Icons.Outlined.FormatListNumbered }, { Icons.Filled.FormatListNumbered }, { Icons.Rounded.FormatListNumbered }),
    Checkbox({ Icons.Outlined.CheckBox }, { Icons.Filled.CheckBox }, { Icons.Rounded.CheckBox }),
    CheckboxEmpty({ Icons.Outlined.CheckBoxOutlineBlank }, { Icons.Filled.CheckBoxOutlineBlank }, { Icons.Rounded.CheckBoxOutlineBlank }),
    Code({ Icons.Outlined.Code }, { Icons.Filled.Code }, { Icons.Rounded.Code }),
    Quote({ Icons.Outlined.FormatQuote }, { Icons.Filled.FormatQuote }, { Icons.Rounded.FormatQuote }),
    Link({ Icons.Outlined.Link }, { Icons.Filled.Link }, { Icons.Rounded.Link }),
    Heading({ Icons.Outlined.Title }, { Icons.Filled.Title }, { Icons.Rounded.Title }),
    Tag({ Icons.Outlined.Tag }, { Icons.Filled.Tag }, { Icons.Rounded.Tag }),
    Inbox({ Icons.Outlined.Inbox }, { Icons.Filled.Inbox }, { Icons.Rounded.Inbox }),
    Today({ Icons.Outlined.Today }, { Icons.Filled.Today }, { Icons.Rounded.Today }),
    Palette({ Icons.Outlined.Palette }, { Icons.Filled.Palette }, { Icons.Rounded.Palette }),
    Font({ Icons.Outlined.TextFields }, { Icons.Filled.TextFields }, { Icons.Rounded.TextFields }),
    Image({ Icons.Outlined.Image }, { Icons.Filled.Image }, { Icons.Rounded.Image }),
    Share({ Icons.Outlined.Share }, { Icons.Filled.Share }, { Icons.Rounded.Share }),
    Sort({ Icons.Outlined.Sort }, { Icons.Filled.Sort }, { Icons.Rounded.Sort }),
    Tree({ Icons.Outlined.AccountTree }, { Icons.Filled.AccountTree }, { Icons.Rounded.AccountTree }),
    FlatList({ Icons.Outlined.ViewList }, { Icons.Filled.ViewList }, { Icons.Rounded.ViewList }),
    Restore({ Icons.Outlined.Restore }, { Icons.Filled.Restore }, { Icons.Rounded.Restore }),
    Info({ Icons.Outlined.Info }, { Icons.Filled.Info }, { Icons.Rounded.Info }),
    Warning({ Icons.Outlined.Warning }, { Icons.Filled.Warning }, { Icons.Rounded.Warning }),
    ChevronLeft({ Icons.Outlined.ChevronLeft }, { Icons.Filled.ChevronLeft }, { Icons.Rounded.ChevronLeft }),
    ChevronRight({ Icons.Outlined.ChevronRight }, { Icons.Filled.ChevronRight }, { Icons.Rounded.ChevronRight }),
    ExpandMore({ Icons.Outlined.ExpandMore }, { Icons.Filled.ExpandMore }, { Icons.Rounded.ExpandMore }),
    ExpandLess({ Icons.Outlined.ExpandLess }, { Icons.Filled.ExpandLess }, { Icons.Rounded.ExpandLess }),
    Event({ Icons.Outlined.Event }, { Icons.Filled.Event }, { Icons.Rounded.Event }),
    Schedule({ Icons.Outlined.Schedule }, { Icons.Filled.Schedule }, { Icons.Rounded.Schedule }),
    Notifications({ Icons.Outlined.Notifications }, { Icons.Filled.Notifications }, { Icons.Rounded.Notifications }),
    Widgets({ Icons.Outlined.Widgets }, { Icons.Filled.Widgets }, { Icons.Rounded.Widgets }),
    Backup({ Icons.Outlined.Backup }, { Icons.Filled.Backup }, { Icons.Rounded.Backup }),
    Language({ Icons.Outlined.Language }, { Icons.Filled.Language }, { Icons.Rounded.Language }),
    Brush({ Icons.Outlined.Brush }, { Icons.Filled.Brush }, { Icons.Rounded.Brush }),
    Apps({ Icons.Outlined.Apps }, { Icons.Filled.Apps }, { Icons.Rounded.Apps }),
    Visibility({ Icons.Outlined.Visibility }, { Icons.Filled.Visibility }, { Icons.Rounded.Visibility }),
    DragHandle({ Icons.Outlined.DragHandle }, { Icons.Filled.DragHandle }, { Icons.Rounded.DragHandle }),
    ViewWeek({ Icons.Outlined.ViewWeek }, { Icons.Filled.ViewWeek }, { Icons.Rounded.ViewWeek }),
    ViewDay({ Icons.Outlined.ViewDay }, { Icons.Filled.ViewDay }, { Icons.Rounded.ViewDay }),
    ViewAgenda({ Icons.Outlined.ViewAgenda }, { Icons.Filled.ViewAgenda }, { Icons.Rounded.ViewAgenda }),
    History({ Icons.Outlined.History }, { Icons.Filled.History }, { Icons.Rounded.History }),
    Bolt({ Icons.Outlined.Bolt }, { Icons.Filled.Bolt }, { Icons.Rounded.Bolt }),
    Download({ Icons.Outlined.Download }, { Icons.Filled.Download }, { Icons.Rounded.Download }),
    Upload({ Icons.Outlined.Upload }, { Icons.Filled.Upload }, { Icons.Rounded.Upload }),
    Refresh({ Icons.Outlined.Refresh }, { Icons.Filled.Refresh }, { Icons.Rounded.Refresh }),
    DriveFileMove({ Icons.Outlined.DriveFileMove }, { Icons.Filled.DriveFileMove }, { Icons.Rounded.DriveFileMove }),
    CreateNewFolder({ Icons.Outlined.CreateNewFolder }, { Icons.Filled.CreateNewFolder }, { Icons.Rounded.CreateNewFolder }),
    Star({ Icons.Outlined.Star }, { Icons.Filled.Star }, { Icons.Rounded.Star }),
    Battery({ Icons.Outlined.BatteryAlert }, { Icons.Filled.BatteryAlert }, { Icons.Rounded.BatteryAlert }),
    Lock({ Icons.Outlined.Lock }, { Icons.Filled.Lock }, { Icons.Rounded.Lock }),
    Copy({ Icons.Outlined.ContentCopy }, { Icons.Filled.ContentCopy }, { Icons.Rounded.ContentCopy }),
    OpenInNew({ Icons.Outlined.OpenInNew }, { Icons.Filled.OpenInNew }, { Icons.Rounded.OpenInNew }),
    Strikethrough({ Icons.Outlined.FormatStrikethrough }, { Icons.Filled.FormatStrikethrough }, { Icons.Rounded.FormatStrikethrough }),
    Swap({ Icons.Outlined.SwapHoriz }, { Icons.Filled.SwapHoriz }, { Icons.Rounded.SwapHoriz }),
    TextSize({ Icons.Outlined.FormatSize }, { Icons.Filled.FormatSize }, { Icons.Rounded.FormatSize });

    fun vector(style: IconStyle): ImageVector = when (style) {
        IconStyle.OUTLINED -> outlined()
        IconStyle.FILLED -> filled()
        IconStyle.ROUNDED -> rounded()
    }
}
