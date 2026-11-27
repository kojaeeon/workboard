$ErrorActionPreference = 'Stop'
$workDir = $PSScriptRoot
$outputDir = Join-Path (Split-Path $workDir -Parent) 'document-generation-example'
New-Item -ItemType Directory -Force -Path $outputDir | Out-Null
$inputFile = [IO.Path]::GetFullPath((Join-Path $workDir 'authoring.xlsx'))
$outputFile = [IO.Path]::GetFullPath((Join-Path $outputDir 'ui-test-report-example.ods'))
$excel = $null
$book = $null
try {
    $excel = New-Object -ComObject Excel.Application
    $excel.Visible = $false
    $excel.DisplayAlerts = $false
    $excel.EnableEvents = $false
    $excel.AskToUpdateLinks = $false
    $excel.AutomationSecurity = 3
    $book = $excel.Workbooks.Open($inputFile, 0, $false)
    $bindings = @{
        REPORT_TITLE = "='보고서'!`$A`$2:`$H`$2"
        PROJECT_NAME = "='보고서'!`$C`$4:`$H`$4"
        AUTHOR = "='보고서'!`$C`$5:`$E`$5"
        REPORT_DATE = "='보고서'!`$G`$5:`$H`$5"
        CASE_ROW = "='케이스'!`$A`$6:`$H`$6"
        STEP_ROW = "='업무단계'!`$A`$6:`$K`$6"
        ACTION_ROW = "='실행상세'!`$A`$6:`$J`$6"
        EVIDENCE_BLOCK = "='증적'!`$A`$5:`$H`$17"
        REVIEW_NOTE = "='보고서'!`$A`$22:`$H`$24"
    }
    foreach ($item in $bindings.GetEnumerator()) { $book.Names.Add($item.Key, $item.Value) | Out-Null }
    $areas = @{'보고서'='A1:H27';'케이스'='A1:H8';'업무단계'='A1:K9';'증적'='A1:H36';'실행상세'='A1:J17';'양식안내'='A1:F36'}
    foreach ($sheet in $book.Worksheets) {
        $sheet.Activate()
        $excel.ActiveWindow.DisplayGridlines = $false
        $sheet.Range('A1').Select() | Out-Null
        $sheet.PageSetup.PrintArea = $areas[$sheet.Name]
        $sheet.PageSetup.PaperSize = 9
        $sheet.PageSetup.Orientation = if ($sheet.Name -in @('보고서','증적')) { 1 } else { 2 }
        $sheet.PageSetup.Zoom = $false
        $sheet.PageSetup.FitToPagesWide = 1
        $sheet.PageSetup.LeftMargin = $excel.CentimetersToPoints(1)
        $sheet.PageSetup.RightMargin = $excel.CentimetersToPoints(1)
        $sheet.PageSetup.TopMargin = $excel.CentimetersToPoints(1.2)
        $sheet.PageSetup.BottomMargin = $excel.CentimetersToPoints(1.2)
        if ($sheet.Name -in @('케이스','업무단계','실행상세')) { $sheet.PageSetup.PrintTitleRows = '$5:$5' }
    }
    $book.Worksheets.Item('보고서').Activate()
    $excel.CalculateFullRebuild()
    if ($book.Worksheets.Item('보고서').Range('C15').Value2 -ne 11100) { throw 'Duration total mismatch before ODS export.' }
    $book.SaveAs($outputFile, 60)
    $book.Close($false)
    [Runtime.InteropServices.Marshal]::FinalReleaseComObject($book) | Out-Null
    $book = $excel.Workbooks.Open($outputFile, 0, $false)
    $excel.CalculateFullRebuild()
    $report = $book.Worksheets.Item('보고서')
    $cases = $book.Worksheets.Item('케이스')
    $steps = $book.Worksheets.Item('업무단계')
    if ($book.Worksheets.Count -ne 6) { throw 'Sheet count mismatch.' }
    if ($report.Range('B12').Value2 -ne 2 -or $report.Range('B13').Value2 -ne 3 -or $report.Range('C15').Value2 -ne 11100) { throw 'ODS totals mismatch.' }
    if ($cases.Range('D6').Value2 -ne '실패' -or $cases.Range('D7').Value2 -ne '건너뜀') { throw 'ODS case state mismatch.' }
    if ($book.Worksheets.Item('증적').Shapes.Count -ne 2) { throw 'Evidence images missing.' }
    foreach ($key in $bindings.Keys) { $book.Names.Item($key).RefersToRange.Address() | Out-Null }
    $steps.Range('G7').Value2 = '성공'
    $excel.CalculateFullRebuild()
    if ($cases.Range('D6').Value2 -ne '성공' -or $report.Range('C13').Value2 -ne 2) { throw 'ODS editable-input recalculation failed.' }
    $steps.Range('G7').Value2 = '실패'
    $excel.CalculateFullRebuild()
    $book.Save()
    $book.Close($false)
    Write-Output "ODS saved and reopened: $outputFile"
    Write-Output 'Verified six sheets, nine named ranges, two embedded images, summary values and live recalculation.'
} finally {
    if ($book) { try { $book.Close($false) } catch {} }
    if ($excel) { $excel.Quit() }
    if ($book) { [Runtime.InteropServices.Marshal]::FinalReleaseComObject($book) | Out-Null }
    if ($excel) { [Runtime.InteropServices.Marshal]::FinalReleaseComObject($excel) | Out-Null }
    [GC]::Collect()
    [GC]::WaitForPendingFinalizers()
}
