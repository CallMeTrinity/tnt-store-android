<?php

declare(strict_types=1);

namespace App\Dto;

use Symfony\Component\Validator\Constraints as Assert;

final readonly class InstalledApp
{
    public function __construct(
        #[Assert\Regex('/^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+$/D')]
        #[Assert\NotBlank]
        #[Assert\Length(max: 255)]
        public string $packageName = '',

        #[Assert\Length(max: 100)]
        public ?string $versionName = null,

        #[Assert\PositiveOrZero]
        public int $versionCode = 0,
    ) {
    }
}
