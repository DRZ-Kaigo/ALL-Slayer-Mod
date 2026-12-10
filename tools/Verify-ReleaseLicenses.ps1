param(
    [Parameter(Mandatory)] [string] $ModJar,
    [Parameter(Mandatory)] [string] $SourcesZip,
    [Parameter(Mandatory)] [string] $UpstreamMoulConfig
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem

$upstreamHash = 'B0411DF615117A0BAA5986C595AB307DA23D5424FFA9780F89445812139E9DAD'
$nestedPath = 'META-INF/jars/moulconfig-26.2-4.7.2.jar'
$notice = 'META-INF/THIRD-PARTY-NOTICES.md'
$requiredLicenses = @{
    'META-INF/licenses/LGPL-3.0.txt' = 'E3A994D82E644B03A792A930F574002658412F62407F5FEE083F2555C5F23118'
    'META-INF/licenses/GPL-3.0.txt'  = '3972DC9744F6499F0F9B2DBF76696F2AE7AD8AF9B23DDE66D6AF86C9DFB36986'
}
$requiredDependencySources = @{
    'third-party/modern-26.2-4.7.2-sources.jar'  = 'BC460144F95CADF33DDF2FBDB79F87A09BA1950517DDE4519EF2A7B4C8EEFA14'
    'third-party/MoulConfig-4.7.2-source.zip'    = 'B36EE0D77833078A045A85F1E3BF86D46C890FA49B65EE7130D9157DA265D9D7'
    'third-party/libninepatch-1.2.0-sources.jar' = '0A38AFADFE0AC7009B6B308C3F7A3453E53F71B92796ACF5E0D2C0DF94BEBC3C'
}

function Get-RequiredEntry($Archive, [string] $Name) {
    $entries = @($Archive.Entries | Where-Object FullName -CEQ $Name)
    if ($entries.Count -ne 1 -or $entries[0].Length -eq 0) {
        throw "Expected one non-empty entry named $Name."
    }
    return $entries[0]
}

function Get-EntryHash($Entry) {
    $stream = $Entry.Open()
    try { return (Get-FileHash -InputStream $stream -Algorithm SHA256).Hash }
    finally { $stream.Dispose() }
}

function Read-EntryText($Entry) {
    $reader = [IO.StreamReader]::new($Entry.Open())
    try { return $reader.ReadToEnd() }
    finally { $reader.Dispose() }
}

try {
    $upstreamPath = (Resolve-Path -LiteralPath $UpstreamMoulConfig).Path
    if ((Get-FileHash -LiteralPath $upstreamPath -Algorithm SHA256).Hash -ne $upstreamHash) {
        throw 'The upstream MoulConfig JAR differs from the verified release.'
    }
    $mod = [IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $ModJar).Path)
    $sources = [IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $SourcesZip).Path)
    $upstream = [IO.Compression.ZipFile]::OpenRead($upstreamPath)

    foreach ($path in $requiredLicenses.Keys) {
        if ((Get-EntryHash (Get-RequiredEntry $mod $path)) -ne $requiredLicenses[$path] -or
            (Get-EntryHash (Get-RequiredEntry $sources "src/main/resources/$path")) -ne $requiredLicenses[$path]) {
            throw "Licence text differs from the verified copy: $path."
        }
    }

    $binaryNotice = Read-EntryText (Get-RequiredEntry $mod $notice)
    $sourceNotice = Read-EntryText (Get-RequiredEntry $sources "src/main/resources/$notice")
    if ($binaryNotice -cne $sourceNotice -or $binaryNotice -notmatch 'MoulConfig' -or
        $binaryNotice -notmatch 'LGPL' -or $binaryNotice -notmatch '--moulconfig-jar') {
        throw 'The third-party notice is inconsistent or lacks MoulConfig licensing or replacement information.'
    }
    $buildScript = Read-EntryText (Get-RequiredEntry $sources 'build.py')
    if ($buildScript -notmatch '--moulconfig-jar') {
        throw 'The source bundle does not provide the documented MoulConfig replacement option.'
    }
    foreach ($path in $requiredDependencySources.Keys) {
        if ((Get-EntryHash (Get-RequiredEntry $sources $path)) -ne $requiredDependencySources[$path]) {
            throw "Dependency source archive differs from the verified copy: $path."
        }
    }

    $metadata = Read-EntryText (Get-RequiredEntry $mod 'fabric.mod.json') | ConvertFrom-Json
    $sourceMetadata = Get-RequiredEntry $sources 'src/main/resources/fabric.mod.json'
    if ((Get-EntryHash (Get-RequiredEntry $mod 'fabric.mod.json')) -ne (Get-EntryHash $sourceMetadata)) {
        throw 'The mod metadata differs between the JAR and source ZIP.'
    }
    if ($metadata.jars.Count -ne 1 -or $metadata.jars[0].file -cne $nestedPath) {
        throw 'The list of embedded dependencies has changed and needs to be reviewed.'
    }

    $buffer = [IO.MemoryStream]::new()
    $stream = (Get-RequiredEntry $mod $nestedPath).Open()
    try { $stream.CopyTo($buffer) } finally { $stream.Dispose() }
    $buffer.Position = 0
    $nested = [IO.Compression.ZipArchive]::new($buffer, [IO.Compression.ZipArchiveMode]::Read)
    $referenceEntries = @($upstream.Entries | Where-Object { !$_.FullName.EndsWith('/') })
    $nestedFiles = @($nested.Entries | Where-Object { !$_.FullName.EndsWith('/') })
    if ($referenceEntries.Count -ne $nestedFiles.Count) {
        throw 'MoulConfig contains added or removed files. Review the dependency before publishing.'
    }
    $reference = Read-EntryText (Get-RequiredEntry $upstream 'fabric.mod.json') | ConvertFrom-Json -AsHashtable
    $descriptor = Read-EntryText (Get-RequiredEntry $nested 'fabric.mod.json') | ConvertFrom-Json -AsHashtable
    $reference['id'] = 'all_slayer_moulconfig'
    $reference['name'] = 'MoulConfig for All-Slayer-Mod'
    $reference['version'] = '4.7.2'
    $reference['license'] = @('LGPL-3.0-or-later', 'MPL-2.0')
    $reference['environment'] = 'client'
    if (($reference.Keys.Count -ne $descriptor.Keys.Count) -or
        (Compare-Object @($reference.Keys) @($descriptor.Keys) -CaseSensitive)) {
        throw 'Unexpected fields in the MoulConfig Fabric descriptor.'
    }
    foreach ($key in $reference.Keys) {
        if ((ConvertTo-Json -InputObject $reference[$key] -Depth 20 -Compress) -cne
            (ConvertTo-Json -InputObject $descriptor[$key] -Depth 20 -Compress)) {
            throw "Unexpected change to the MoulConfig Fabric descriptor: $key."
        }
    }
    foreach ($entry in $referenceEntries) {
        if ($entry.FullName -ceq 'fabric.mod.json') { continue }
        $matches = @($nestedFiles | Where-Object FullName -CEQ $entry.FullName)
        if ($matches.Count -ne 1 -or (Get-EntryHash $entry) -ne (Get-EntryHash $matches[0])) {
            throw "MoulConfig was modified: $($entry.FullName). Review the dependency before publishing."
        }
    }
    Write-Output "Distribution check passed for $($metadata.version)."
} catch {
    Write-Error -ErrorAction Continue "Publication blocked: $($_.Exception.Message)"
    exit 1
} finally {
    if ($nested) { $nested.Dispose() }
    if ($buffer) { $buffer.Dispose() }
    if ($upstream) { $upstream.Dispose() }
    if ($sources) { $sources.Dispose() }
    if ($mod) { $mod.Dispose() }
}
