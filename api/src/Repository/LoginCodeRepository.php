<?php

declare(strict_types=1);

namespace App\Repository;

use App\Entity\LoginCode;
use Doctrine\Bundle\DoctrineBundle\Repository\ServiceEntityRepository;
use Doctrine\Persistence\ManagerRegistry;

/**
 * Tout passe par des requêtes atomiques : deux essais simultanés ne peuvent ni
 * dépasser la limite, ni utiliser deux fois le même code.
 *
 * @extends ServiceEntityRepository<LoginCode>
 */
class LoginCodeRepository extends ServiceEntityRepository
{
    public function __construct(ManagerRegistry $registry)
    {
        parent::__construct($registry, LoginCode::class);
    }

    public function replace(string $email, string $codeHash, \DateTimeImmutable $expiresAt): void
    {
        $this->getEntityManager()->getConnection()->executeStatement(
            'INSERT INTO login_code (email, code_hash, expires_at, attempts) VALUES (:email, :hash, :expires, 0)
             ON DUPLICATE KEY UPDATE code_hash = VALUES(code_hash), expires_at = VALUES(expires_at), attempts = 0',
            ['email' => $email, 'hash' => $codeHash, 'expires' => $expiresAt->format('Y-m-d H:i:s')],
        );
    }

    /** Compte un essai. Renvoie `false` si le code est absent, expiré ou épuisé. */
    public function registerAttempt(string $email, \DateTimeImmutable $now): bool
    {
        return 1 === $this->getEntityManager()->createQuery(
            'UPDATE App\Entity\LoginCode c SET c.attempts = c.attempts + 1
             WHERE c.email = :email AND c.expiresAt > :now AND c.attempts < :max'
        )->execute(['email' => $email, 'now' => $now, 'max' => LoginCode::MAX_ATTEMPTS]);
    }

    /** Supprime le code s'il est bon. Renvoie `false` sinon. */
    public function consume(string $email, string $codeHash): bool
    {
        return 1 === $this->getEntityManager()->createQuery(
            'DELETE FROM App\Entity\LoginCode c WHERE c.email = :email AND c.codeHash = :hash'
        )->execute(['email' => $email, 'hash' => $codeHash]);
    }

    public function forget(string $email): void
    {
        $this->getEntityManager()->createQuery('DELETE FROM App\Entity\LoginCode c WHERE c.email = :email')
            ->execute(['email' => $email]);
    }

    public function purgeExpired(\DateTimeImmutable $now): void
    {
        $this->getEntityManager()->createQuery('DELETE FROM App\Entity\LoginCode c WHERE c.expiresAt <= :now')
            ->execute(['now' => $now]);
    }
}
