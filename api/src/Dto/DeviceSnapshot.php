<?php

declare(strict_types=1);

namespace App\Dto;

use Symfony\Component\Validator\Constraints as Assert;

final readonly class DeviceSnapshot
{
    /**
     * @param array<InstalledApp> $apps un objet JSON donne des clés quelconques
     */
    public function __construct(
        #[Assert\NotBlank]
        #[Assert\Length(max: 100)]
        public string $name = '',

        #[Assert\Valid]
        #[Assert\Count(max: 200)]
        public array $apps = [],
    ) {
    }
}
