<?php

declare(strict_types=1);

namespace App\Security;

use App\Repository\LoginCodeRepository;
use Psr\Clock\ClockInterface;
use Symfony\Bridge\Twig\Mime\TemplatedEmail;
use Symfony\Component\DependencyInjection\Attribute\Autowire;
use Symfony\Component\Mailer\Exception\TransportExceptionInterface;
use Symfony\Component\Mailer\MailerInterface;
use Symfony\Component\Mime\Address;

final readonly class LoginCodeManager
{
    public const int LIFETIME_MINUTES = 10;

    public function __construct(
        private LoginCodeRepository $codes,
        private MailerInterface $mailer,
        private ClockInterface $clock,
        #[Autowire('%kernel.secret%')]
        #[\SensitiveParameter]
        private string $secret,
        #[Autowire('%env(MAILER_FROM)%')]
        private string $from,
    ) {
    }

    /**
     * @throws TransportExceptionInterface si l'email n'a pas pu partir
     */
    public function send(string $email): void
    {
        $now = $this->clock->now();
        $code = \sprintf('%06d', random_int(0, 999_999));

        $this->codes->purgeExpired($now);
        $this->codes->replace($email, $this->hash($email, $code), $now->modify('+'.self::LIFETIME_MINUTES.' minutes'));

        try {
            $this->mailer->send(
                (new TemplatedEmail())
                    ->from(new Address($this->from, 'TNT Store'))
                    ->to($email)
                    // Le code dans l'objet se lit depuis la notification, sans ouvrir l'email.
                    ->subject($code.' est ton code TNT Store')
                    ->textTemplate('email/login_code.txt.twig')
                    ->htmlTemplate('email/login_code.html.twig')
                    ->context(['code' => $code, 'minutes' => self::LIFETIME_MINUTES]),
            );
        } catch (TransportExceptionInterface $e) {
            $this->codes->forget($email);

            throw $e;
        }
    }

    public function verify(string $email, #[\SensitiveParameter] string $code): bool
    {
        // L'essai est compté avant la comparaison, qu'il soit bon ou mauvais.
        return $this->codes->registerAttempt($email, $this->clock->now())
            && $this->codes->consume($email, $this->hash($email, $code));
    }

    private function hash(string $email, #[\SensitiveParameter] string $code): string
    {
        return hash_hmac('sha256', $email.'|'.$code, $this->secret);
    }
}
