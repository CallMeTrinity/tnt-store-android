<?php

declare(strict_types=1);

namespace App\Dto;

use Symfony\Component\Validator\Constraints as Assert;

final readonly class ReportRequest
{
    public function __construct(
        #[Assert\NotBlank]
        #[Assert\Length(max: 255)]
        #[Assert\Regex('/^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+$/D')]
        public string $packageName = '',

        #[Assert\NotBlank]
        #[Assert\Regex('/^[\w.+-]{1,100}$/D')]
        public string $appVersion = '',

        /** Le type d'échec, par exemple `conflict`. L'app peut en ajouter sans changer l'API. */
        #[Assert\NotBlank]
        #[Assert\Regex('/^[a-z_]{1,50}$/D')]
        public string $error = '',

        /** Le message d'Android, quand il y en a un. */
        #[Assert\Length(max: 500)]
        public ?string $detail = null,

        #[Assert\NotBlank]
        #[Assert\Length(max: 100)]
        public string $deviceModel = '',

        /** Le niveau d'API d'Android, par exemple 37 pour Android 17. */
        #[Assert\Range(min: 1, max: 1000)]
        public int $androidApi = 0,

        #[Assert\NotBlank]
        #[Assert\Regex('/^[\w.+-]{1,100}$/D')]
        public string $storeVersion = '',
    ) {
    }
}
