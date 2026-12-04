<?php
$Pattern = "roygbv";

$File = $argv[1];

$Contents = file_get_contents($File);

if (!$Contents) {
    printf("Could not read file %s!\n", $File);

    exit(1);
}

$Line = trim($Contents);

$Cursor = 0;
$Moves  = 0;
$Pos    = 0;

while (isset($Line[$Cursor])) {
    $Next = $Line[$Cursor];

    do {
        $Pos++;
        $Moves++;

        if ($Pos > 5) {
            $Pos = 0;
        }
    } while ($Pattern[$Pos] != $Next);

    $Cursor++;
}

printf("Total distance: %u.\n", $Moves);

$PatternCounts = ($Line === '') ? [] : array_count_values(str_split($Line));

// Greedy order from 'r' (0): repeat current color (dist 6), then step backwards around the cycle.
$Order    = [0, 5, 4, 3, 2, 1];
$Pos      = 0;
$MaxMoves = 0;

foreach ($Order as $Target) {
    $Count = $PatternCounts[$Pattern[$Target]] ?? 0;

    if ($Count === 0) {
        continue;
    }

    $Step = ($Target === $Pos) ? 6 : ($Target - $Pos + 6) % 6;

    $MaxMoves += $Step + ($Count - 1) * 62;
    $Pos = $Target;
}

printf("Max distance: %u.\n", $MaxMoves);

exit(0);
