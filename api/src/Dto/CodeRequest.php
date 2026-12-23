<?php

declare(strict_types=1);

namespace App\Dto;

use Symfony\Component\Validator\Constraints as Assert;

final readonly class CodeRequest
{
    #[Assert\NotBlank]
    #[Assert\Email(mode: Assert\Email::VALIDATION_MODE_HTML5)]
    #[Assert\Length(max: 180)]
    public string $email;

    public function __construct(string $email = '')
    {
        // Une même boîte ne doit pas donner deux comptes selon les majuscules.
        $this->email = mb_strtolower(mb_trim($email));
    }
}
