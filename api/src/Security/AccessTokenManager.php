<?php

declare(strict_types=1);

namespace App\Security;

use App\Entity\AccessToken;
use App\Entity\User;
use App\Repository\AccessTokenRepository;
use Doctrine\ORM\EntityManagerInterface;
use Psr\Clock\ClockInterface;

final readonly class AccessTokenManager
{
    /** Une session inutilisée pendant ce délai se ferme. */
    private const string LIFETIME = '180 days';

    public function __construct(
        private AccessTokenRepository $tokens,
        private EntityManagerInterface $entityManager,
        private ClockInterface $clock,
    ) {
    }

    /** Renvoie le jeton en clair. C'est la seule fois où il existe côté serveur. */
    public function create(User $user): string
    {
        $token = 'tnt_'.rtrim(strtr(base64_encode(random_bytes(32)), '+/', '-_'), '=');
        $this->entityManager->persist(new AccessToken($user, $this->hash($token), $this->clock->now()));
        $this->entityManager->flush();

        return $token;
    }

    public function find(#[\SensitiveParameter] string $token): ?AccessToken
    {
        $accessToken = $this->tokens->findOneBy(['tokenHash' => $this->hash($token)]);
        if (null === $accessToken) {
            return null;
        }

        $now = $this->clock->now();
        if ($accessToken->getLastUsedAt() < $now->modify('-'.self::LIFETIME)) {
            $this->entityManager->remove($accessToken);
            $this->entityManager->flush();

            return null;
        }
        // Une écriture par jour suffit, inutile d'en faire une par requête.
        if ($accessToken->getLastUsedAt() < $now->modify('-1 day')) {
            $accessToken->touch($now);
            $this->entityManager->flush();
        }

        return $accessToken;
    }

    public function revoke(#[\SensitiveParameter] string $token): void
    {
        $accessToken = $this->tokens->findOneBy(['tokenHash' => $this->hash($token)]);
        if (null !== $accessToken) {
            $this->entityManager->remove($accessToken);
            $this->entityManager->flush();
        }
    }

    /** Sans sel ni lenteur : le jeton est aléatoire sur 256 bits, il ne se devine pas. */
    private function hash(#[\SensitiveParameter] string $token): string
    {
        return hash('sha256', $token);
    }
}
