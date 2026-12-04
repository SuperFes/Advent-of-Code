<?php
function CountRectangles(array &$Lines, int $StartX, int $StartY, $MaxX, $MaxY): int
{
    $Rectangles = 0;

    for ($EndX = $StartX + 1; $EndX < $MaxX; $EndX++) {
        for ($EndY = $StartY + 1; $EndY < $MaxY; $EndY++) {
            if ($Lines[$StartY][$EndX] == '#' &&
                $Lines[$EndY][$StartX] == '#' &&
                $Lines[$EndY][$EndX] == '#') {
                $Squares++;
            }
        }
    }

    return $Rectangles;
}

function CountSquares(array &$Lines, int $StartX, int $StartY, $MaxX, $MaxY): int
{
    $Squares = 0;

    for ($EndX = $StartX + 1, $EndY = $StartY + 1; $EndX < $MaxX && $EndY < $MaxY; $EndX++, $EndY++) {
        if ($Lines[$StartY][$EndX] == '#' &&
            $Lines[$EndY][$StartX] == '#' &&
            $Lines[$EndY][$EndX] == '#') {
            $Squares++;
        }
    }

    return $Squares;
}

function CountAllSquares(array &$Lines, int $StartX, int $StartY, $MaxX, $MaxY): int
{
    $Squares = 0;

    $MaxDx = min($MaxX - 1 - $StartX, $MaxY - 1 - $StartY);

    for ($dx = 1; $dx <= $MaxDx; $dx++) {
        $MaxDy = min($StartX, $MaxY - 1 - $StartY - $dx);

        for ($dy = 0; $dy <= $MaxDy; $dy++) {
            if ($Lines[$StartY + $dy][$StartX + $dx] == '#' &&
                $Lines[$StartY + $dx][$StartX - $dy] == '#' &&
                $Lines[$StartY + $dx + $dy][$StartX + $dx - $dy] == '#') {
                $Squares++;
            }
        }
    }

    return $Squares;
}

$File = $argv[1];

$Contents = file_get_contents($File);

if (!$Contents) {
    printf("Could not read file %s!\n", $File);

    exit(1);
}

$Lines = explode("\n", trim($Contents));

$Width = strlen($Lines[0]);
$Height = count($Lines);

$TotalSquares = 0;

for ($x = 0; $x < $Width; $x++) {
    for ($y = 0; $y < $Height; $y++) {
        if ($Lines[$y][$x] == '#') {
            $TotalSquares += CountSquares($Lines, $x, $y, $Width, $Height);
        }
    }
}

printf("Total squares: %u\n", $TotalSquares);

$AllSquares = 0;

for ($x = 0; $x < $Width; $x++) {
    for ($y = 0; $y < $Height; $y++) {
        if ($Lines[$y][$x] == '#') {
            $AllSquares += CountAllSquares($Lines, $x, $y, $Width, $Height);
        }
    }
}

printf("Total squares (any rotation): %u\n", $AllSquares);

exit(0);
