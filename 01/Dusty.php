<?php
$File = $argv[1];

$Contents = file_get_contents($File);

if (!$Contents) {
    printf("Could not read file %s!\n", $File);

    exit(1);
}

$Lines = explode("\n", $Contents);

$Counts = [];

foreach ($Lines as $Line) {
    if (!$Line) {
        continue;
    }

    if (!isset($Counts[$Line])) {
        $Counts[$Line] = 1;
    } else {
        $Counts[$Line]++;
    }
}

uasort($Counts, function ($left, $right) {
    return $left - $right;
});

$MinTotal = 1;
$MaxTotal = 1;

$Keys = array_keys($Counts);

for ($i = 0; $i < 3; $i++) {
    $Bottom = (int)array_pop($Keys);
    $Top    = (int)array_shift($Keys);

    print_r([$Bottom, $Top]);

    $MaxTotal *= $Bottom;
    $MinTotal *= $Top;
}

printf("Max total: %u\n", $MaxTotal);
printf("Min total: %u\n", $MinTotal);

exit(0);
