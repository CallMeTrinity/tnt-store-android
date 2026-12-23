<?php

declare(strict_types=1);

namespace App\Entity;

use App\Repository\LoginCodeRepository;
use Doctrine\DBAL\Types\Types;
use Doctrine\ORM\Mapping as ORM;

/** Le dernier code envoyé à une adresse. En demander un autre remplace celui-ci. */
#[ORM\Entity(repositoryClass: LoginCodeRepository::class)]
class LoginCode
{
    public const int MAX_ATTEMPTS = 5;

    #[ORM\Column(type: Types::SMALLINT)]
    private int $attempts = 0;

    public function __construct(
        #[ORM\Id]
        #[ORM\Column(length: 180)]
        private string $email,

        /** Empreinte à clé secrète : un code à 6 chiffres se devine à partir d'une empreinte simple. */
        #[ORM\Column(length: 64)]
        private string $codeHash,

        #[ORM\Column(type: Types::DATETIME_IMMUTABLE)]
        private \DateTimeImmutable $expiresAt,
    ) {
    }

    public function getEmail(): string
    {
        return $this->email;
    }

    public function getCodeHash(): string
    {
        return $this->codeHash;
    }

    public function getExpiresAt(): \DateTimeImmutable
    {
        return $this->expiresAt;
    }

    public function getAttempts(): int
    {
        return $this->attempts;
    }
}
