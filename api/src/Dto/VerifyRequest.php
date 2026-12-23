<?php

declare(strict_types=1);

namespace App\Dto;

use Symfony\Component\Validator\Constraints as Assert;

final readonly class VerifyRequest
{
    #[Assert\NotBlank]
    #[Assert\Email(mode: Assert\Email::VALIDATION_MODE_HTML5)]
    #[Assert\Length(max: 180)]
    public string $email;

    public function __construct(
        string $email = '',
        #[Assert\Regex('/^\d{6}$/D')]
        #[Assert\NotBlank]
        public string $code = '',
    ) {
        $this->email = mb_strtolower(mb_trim($email));
    }
}
